using System; using System.Collections.Generic; using System.Drawing; using System.Drawing.Drawing2D; using System.Drawing.Text; using System.IO; using System.Linq; using System.Runtime.InteropServices; using System.Text; using System.Text.RegularExpressions; using System.Threading; using System.Windows.Forms; using PakerKeyboard.Core;
namespace PakerKeyboard {
/// <summary>Pływające okno klawiatury. Nigdy nie przejmuje kursora: pisze do programu, w którym użytkownik właśnie jest.</summary>
sealed partial class KeyboardForm : Form {
    readonly KeyMap lay = new KeyMap(); Look look; float s = 1; int mode, shift; bool manual, auto; Lang lang = Lang.Of("pl"); readonly System.Windows.Forms.Timer tick = new System.Windows.Forms.Timer { Interval = 15 };
    public Action OpenSettings = () => { }; public string TestLog;

    public KeyboardForm() {
        FormBorderStyle = FormBorderStyle.None; ShowInTaskbar = false; TopMost = true; StartPosition = FormStartPosition.Manual; AutoScaleMode = AutoScaleMode.None; this.Text = "Keyboard by Paker"; SetStyle(ControlStyles.AllPaintingInWmPaint | ControlStyles.UserPaint | ControlStyles.OptimizedDoubleBuffer | ControlStyles.Opaque, true);
        look = new Look(Prefs.Dark); tick.Tick += (o, e) => Tick(); Prefs.Changed += () => { if (IsHandleCreated) BeginInvoke((Action)Refit); };
    }
    protected override bool ShowWithoutActivation => true;
    protected override CreateParams CreateParams { get { var p = base.CreateParams; p.ExStyle |= 0x08000000 | 0x80 | 8; p.ClassStyle |= 0x20000; return p; } } // NOACTIVATE, TOOLWINDOW, TOPMOST, cień
    protected override void OnHandleCreated(EventArgs e) { base.OnHandleCreated(e); try { int r = 2; Native.DwmSetWindowAttribute(Handle, 33, ref r, 4); int no = 0; for (int f = 1; f <= 11; f++) Native.SetWindowFeedbackSetting(Handle, f, 0, 4, ref no); Native.AddClipboardFormatListener(Handle); } catch (EntryPointNotFoundException) { } catch (DllNotFoundException) { } }

    /* ---------------- wielkość i miejsce ---------------- */
    float RowH { get { switch (Prefs.Int("size")) { case 0: return 46; case 2: return 62; case 3: return 74; default: return 54; } } }
    float StripH => 44 * s; float PcH => (Prefs.Int("size") == 3 ? 42 : 34) * s; bool Pc => Prefs.On("pc"); bool Big => Prefs.Int("size") == 3;
    public void Refit() {
        look = new Look(Prefs.Dark); s = Native.Scale(Handle); var wa = Screen.FromPoint(Location).WorkingArea; bool dock = Prefs.On("dock"); int rows = 4 + (Prefs.On("numbers") ? 1 : 0);
        float h = StripH + (Pc ? PcH : 0) + RowH * s * rows + 4 * s, w = dock ? wa.Width : Math.Min(wa.Width, RowH * 13.5f * s); h = Math.Min(h, wa.Height * (dock ? .5f : .6f)); Size = new Size((int)w, (int)h);
        if (dock) Location = new Point(wa.Left, wa.Bottom - Height); else { int x = Prefs.Get("x") is int px ? px : wa.Left + (wa.Width - Width) / 2, y = Prefs.Get("y") is int py ? py : wa.Bottom - Height - (int)(8 * s); var v = Screen.FromPoint(new Point(x + Width / 2, y + Height / 2)).WorkingArea; Location = new Point(Math.Max(v.Left, Math.Min(v.Right - Width, x)), Math.Max(v.Top, Math.Min(v.Bottom - Height, y))); }
        if (lang.Code != Prefs.Active || Store.Engine == null || !opened) LoadLang(); else Relay();
    }
    bool opened;
    void LoadLang() { opened = true; lang = Lang.Of(Prefs.Active); string second = Prefs.On("both") && lang.Latin ? Prefs.Langs.FirstOrDefault(l => l != lang.Code && Lang.Of(l).Latin) : null; Relay(); Store.Open(lang.Code, second, () => { if (IsHandleCreated) BeginInvoke((Action)(() => { Fresh(); })); }); }
    void Relay() {
        lay.Build(lang, mode, shift, Prefs.On("numbers"), Pc, Prefs.Langs.Count > 1, new RectangleF(3 * s, StripH, Width - 6 * s, Height - StripH - 4 * s), PcH); if (panel != null) panel(); Strip(); Invalidate();
        if (TestLog != null) try { File.WriteAllText(TestLog, lang.Code + " " + mode + " " + shift + " " + string.Join(" ", lay.Keys.Select(k => k.Code + ":" + (int)(Left + k.Cx) + ":" + (int)(Top + k.Cy))) + "\n" + string.Join("\n", hots.Where(q => q.Id != null).Select(q => q.Id + "\t" + (int)(Left + q.R.X + q.R.Width / 2) + "\t" + (int)(Top + q.R.Y + q.R.Height / 2)))); } catch { }
    }
    public void Open() { if (Visible) return; Refit(); Show(); Native.SetWindowPos(Handle, new IntPtr(-1), 0, 0, 0, 0, 0x13); FieldReset(); Focuser.Ask(); }
    public void Shut() { StopVoice(); panel = null; ResetWord(); Hide(); Store.Save(); }

    /* ---------------- pasek i panele ---------------- */
    sealed class Hot { public string Id; public RectangleF R; public Action Act, Hold; public Action<Graphics, Hot, bool> Draw; public bool Panel; }
    List<Hot> hots = new List<Hot>(); Action panel; readonly Clips clips = new Clips(); string clipWarn, warn; long clipSeen; int page;
    enum Sm { Tools, Words, Note, Paste, Warn, Forget } Sm sm = Sm.Tools; List<string> words = new List<string>(); int best = -1; string note = "", forget; bool secret, plain; bool toolsByUser;

    void Txt(Graphics g, string t, RectangleF r, float size, Color c, bool bold = false, StringAlignment h = StringAlignment.Center, bool wrap = false) { using (var f = new Font("Segoe UI", size * s, bold ? FontStyle.Bold : FontStyle.Regular, GraphicsUnit.Pixel)) using (var b = new SolidBrush(c)) using (var sf = new StringFormat(wrap ? 0 : StringFormatFlags.NoWrap) { Alignment = h, LineAlignment = StringAlignment.Center, Trimming = StringTrimming.EllipsisCharacter }) g.DrawString(t, f, b, r, sf); }
    Hot IconHot(string id, string icon, RectangleF r, Action a, Color? c = null, bool pan = false) => new Hot { Id = id, R = r, Act = a, Panel = pan, Draw = (g, h, d) => { if (d) Look.Fill(g, h.R, 8 * s, look.Down); float q = 23 * s; Look.Icon(g, icon, new RectangleF(h.R.X + (h.R.Width - q) / 2, h.R.Y + (h.R.Height - q) / 2, q, q), c ?? look.Ink); } };
    Hot Chip(string id, string t, RectangleF r, bool strong, Action a, bool pan = false) => new Hot { Id = id, R = r, Act = a, Panel = pan, Draw = (g, h, d) => { Look.Fill(g, h.R, 14 * s, d ? look.Down : strong ? look.Acc : look.Key); Txt(g, t, h.R, 14, strong ? look.OnAcc : look.Ink, true); } };
    float Wide(string t, float size) { using (var g = CreateGraphics()) using (var f = new Font("Segoe UI", size * s, FontStyle.Bold, GraphicsUnit.Pixel)) return g.MeasureString(t, f).Width; }

    void Strip() {
        hots.RemoveAll(h => !h.Panel); float H = StripH, b = 42 * s, x = 0; void Add(Hot h) => hots.Add(h);
        Add(new Hot { Id = "przenies", R = new RectangleF(0, 0, 30 * s, H), Draw = (g, h, d) => { if (!Prefs.On("dock")) Look.Icon(g, "grip", new RectangleF(5 * s, (H - 20 * s) / 2, 20 * s, 20 * s), look.Soft); } }); x = Prefs.On("dock") ? 4 * s : 30 * s;
        bool w = sm == Sm.Words; Add(IconHot("wiecej", w ? "more" : words.Count > 0 && toolsByUser ? "less" : "keys", new RectangleF(x, 0, b, H), () => { if (sm == Sm.Words) { toolsByUser = true; sm = Sm.Tools; } else if (words.Count > 0) sm = Sm.Words; Relay(); }, look.Soft)); x += b;
        float right = Width - 4 * s; Add(IconHot("ukryj", "close", new RectangleF(right - b, 0, b, H), Shut, look.Soft)); right -= b; if (sm != Sm.Warn) { Add(IconHot("mikrofon", "mic", new RectangleF(right - b, 0, b, H), Voice)); right -= b; } var m = new RectangleF(x, 0, right - x, H);
        switch (sm) {
            case Sm.Tools: { var t = new (string, string, Action)[] { ("schowek", "clip", () => Toggle(ClipPanel)), ("skroty", "short", () => Toggle(ShortPanel)), ("emoji", "emoji", Emoji), ("polozenie", "hand", () => Prefs.Set("dock", !Prefs.On("dock"))), ("ustawienia", "gear", () => OpenSettings()) }; float cw = m.Width / t.Length; for (int i = 0; i < t.Length; i++) Add(IconHot(t[i].Item1, t[i].Item2, new RectangleF(m.X + i * cw, 0, cw, H), t[i].Item3)); break; }
            case Sm.Words: {
                var l = words.Take(3).ToList(); int[] o = l.Count < 2 ? new[] { 0 } : best == 1 || best == -1 && comp.Length > 0 && glided == null ? new[] { 0, 1, 2 } : l.Count == 3 ? new[] { 1, 0, 2 } : new[] { 0, 1 }; o = o.Where(i => i < l.Count).ToArray(); float cw = m.Width / o.Length;
                for (int q = 0; q < o.Length; q++) { int i = o[q]; string t = l[i]; bool line = q > 0; Add(new Hot { Id = "slowo" + i + "=" + t, R = new RectangleF(m.X + q * cw, 0, cw, H), Act = () => Pick(t), Hold = () => { forget = t; sm = Sm.Forget; Relay(); }, Draw = (g, h, d) => { if (d) Look.Fill(g, h.R, 8 * s, look.Down); if (line) using (var pen = new Pen(look.Line, s)) g.DrawLine(pen, h.R.X, 12 * s, h.R.X, H - 12 * s); Txt(g, t.Replace('\n', ' '), RectangleF.Inflate(h.R, -4 * s, 0), Big ? 21 : 17, look.Ink, i == best); } }); } break; }
            case Sm.Note: Add(new Hot { R = m, Draw = (g, h, d) => Txt(g, note, h.R, 13, look.Soft, false, StringAlignment.Center, true) }); break;
            case Sm.Paste: { var c = clips.Fresh; if (c == null) { sm = Sm.Tools; Strip(); return; } bool bad = clipWarn != null; Add(new Hot { Id = "wklej", R = new RectangleF(m.X + 4 * s, 5 * s, m.Width - b, H - 10 * s), Act = () => Paste(c.t), Draw = (g, h, d) => { Look.Fill(g, h.R, 16 * s, d ? look.Down : bad ? look.WarnBg : look.Key); Look.Icon(g, bad ? "warn" : "clip", new RectangleF(h.R.X + 10 * s, h.R.Y + (h.R.Height - 20 * s) / 2, 20 * s, 20 * s), bad ? look.Warn : look.Ink); Txt(g, (bad ? Tx.T("ochrona:notice") : Tx.T("Wklej")) + ": " + c.t.Substring(0, Math.Min(80, c.t.Length)).Replace('\n', ' ').Replace('\r', ' '), new RectangleF(h.R.X + 36 * s, h.R.Y, h.R.Width - 46 * s, h.R.Height), 15, look.Ink, false, StringAlignment.Near); } }); Add(IconHot("odrzuc", "close", new RectangleF(m.Right - b, 0, b, H), () => { clipSeen = c.c; Fresh(); }, look.Soft)); break; }
            case Sm.Warn: Add(new Hot { Id = "ostrzezenie", R = m, Act = () => { warn = null; Fresh(); }, Draw = (g, h, d) => { using (var br = new SolidBrush(look.WarnBg)) g.FillRectangle(br, h.R); Look.Icon(g, "warn", new RectangleF(h.R.X + 8 * s, (H - 24 * s) / 2, 24 * s, 24 * s), look.Warn); Txt(g, warn == "blik" ? Tx.T("Kod BLIK to pieniądze. Zanim go wyślesz, zadzwoń do tej osoby.") : Tx.T("To wygląda na numer karty. Nie wysyłaj go w wiadomości."), new RectangleF(h.R.X + 38 * s, 0, h.R.Width - 42 * s, H), 13.5f, look.Ink, true, StringAlignment.Near, true); } }); break;
            case Sm.Forget: { string t = Tx.T("Zapomnij"); float cw = Wide(t, 14) + 26 * s; Add(new Hot { R = new RectangleF(m.X, 0, m.Width - cw - b, H), Draw = (g, h, d) => Txt(g, Tx.T("Nie podpowiadać więcej: „{n}”?").Replace("{n}", forget), h.R, 14, look.Ink, false, StringAlignment.Near, true) }); Add(Chip("zapomnij", t, new RectangleF(m.Right - cw - b, 6 * s, cw, H - 12 * s), true, () => { var e = Store.Engine; string w1 = forget; Store.Do(() => e?.Forget(w1)); if (comp.Length > 0 && glided == null) Ask(); else Fresh(); })); Add(IconHot("nie", "close", new RectangleF(m.Right - b, 0, b, H), () => { sm = Sm.Words; Relay(); }, look.Soft)); break; }
        }
    }
    void Toggle(Action p) { if (panel == p) { ClosePanel(); return; } StopVoice(); page = 0; panel = p; if (sm == Sm.Words) sm = Sm.Tools; Relay(); }
    void ClosePanel() { StopVoice(); panel = null; hots.Clear(); Fresh(); Relay(); }
    RectangleF Area => new RectangleF(8 * s, StripH, Width - 16 * s, Height - StripH - 8 * s);
    void Rows(string title, string empty, int count, Func<int, (string t, string key, bool pin)> get, Action<int> pick, Action<int> pin, Action<int> del) {
        hots.RemoveAll(h => h.Panel); var a = Area; float th = 34 * s, rh = 44 * s; hots.Add(new Hot { Panel = true, R = new RectangleF(a.X, a.Y, a.Width, th), Draw = (g, h, d) => Txt(g, title, h.R, 15, look.Ink, true, StringAlignment.Near) }); int per = Math.Max(1, (int)((a.Height - th) / rh)); page = Math.Max(0, Math.Min(page, (count - 1) / per));
        hots.Add(IconHot("klawiatura", "keys", new RectangleF(a.Right - 44 * s, a.Y, 44 * s, th), ClosePanel, look.Soft, true)); if (count > per) { hots.Add(IconHot("dol", "down", new RectangleF(a.Right - 92 * s, a.Y, 44 * s, th), () => { page++; Relay(); }, look.Ink, true)); hots.Add(IconHot("gora", "up", new RectangleF(a.Right - 136 * s, a.Y, 44 * s, th), () => { page--; Relay(); }, look.Ink, true)); }
        if (count == 0) hots.Add(new Hot { Panel = true, R = new RectangleF(a.X, a.Y + th, a.Width, a.Height - th), Draw = (g, h, d) => Txt(g, empty, RectangleF.Inflate(h.R, -20 * s, 0), 15, look.Soft, false, StringAlignment.Center, true) });
        for (int q = 0; q < per && page * per + q < count; q++) { int i = page * per + q; var (t, k, pd) = get(i); var r = new RectangleF(a.X, a.Y + th + q * rh, a.Width, rh - 5 * s); float side = (pin != null ? 40 * s : 0) + (del != null ? 40 * s : 0);
            hots.Add(new Hot { Id = "poz" + i, Panel = true, R = r, Act = () => pick(i), Draw = (g, h, d) => { Look.Fill(g, h.R, 10 * s, d ? look.Down : look.Key); float x = h.R.X + 12 * s; if (k != null) { Txt(g, k, new RectangleF(x, h.R.Y, 110 * s, h.R.Height), 15, look.AccText, true, StringAlignment.Near); x += 118 * s; } Txt(g, t.Replace("\r", "").Replace('\n', ' '), new RectangleF(x, h.R.Y, h.R.Right - x - side, h.R.Height), 15, look.Ink, false, StringAlignment.Near); } });
            if (del != null) hots.Add(IconHot("usun" + i, "trash", new RectangleF(r.Right - 40 * s, r.Y, 40 * s, r.Height), () => { del(i); Relay(); }, look.Soft, true)); if (pin != null) hots.Add(IconHot("przypnij" + i, "pin", new RectangleF(r.Right - 80 * s, r.Y, 40 * s, r.Height), () => { pin(i); Relay(); }, pd ? look.AccText : look.Soft, true)); }
    }
    void ClipPanel() { clips.Clean(); var l = clips.List.OrderByDescending(c => c.p).ToList(); Rows(Tx.T("Schowek"), Tx.T("Tu pojawi się to, co skopiujesz. Po godzinie znika, chyba że to przypniesz."), l.Count, i => (l[i].t.Substring(0, Math.Min(200, l[i].t.Length)).Trim(), null, l[i].p), i => { ClosePanel(); Paste(l[i].t); }, i => clips.Pin(l[i]), i => clips.Remove(l[i])); }
    void ShortPanel() { var l = Prefs.Shortcuts; Rows(Tx.T("Skróty"), Tx.T("Skrót to np. „adr”, który zamienia się w cały adres. Dodasz go w ustawieniach."), l.Count, i => (l[i].Value, l[i].Key, false), i => { ClosePanel(); Accept(); Out(l[i].Value); }, null, null); }
    string scamText, scamKind;
    void ScamPanel() {
        hots.RemoveAll(h => h.Panel); var a = Area; float bh = 46 * s; hots.Add(new Hot { Panel = true, R = new RectangleF(a.X, a.Y, a.Width, a.Height - bh - 6 * s), Draw = (g, h, d) => { Look.Icon(g, "warn", new RectangleF(h.R.X, h.R.Y + 4 * s, 28 * s, 28 * s), look.Warn); Txt(g, Tx.T("ochrona:notice"), new RectangleF(h.R.X + 38 * s, h.R.Y, h.R.Width - 40 * s, 36 * s), Big ? 23 : 19, look.Warn, true, StringAlignment.Near); Txt(g, Tx.T("ochrona:" + scamKind) + "\n\n„" + scamText.Substring(0, Math.Min(140, scamText.Length)).Trim().Replace('\n', ' ') + "”", new RectangleF(h.R.X, h.R.Y + 38 * s, h.R.Width, h.R.Height - 38 * s), Big ? 20 : 16.5f, look.Ink, false, StringAlignment.Near, true); } });
        hots.Add(Chip("mimo", Tx.T("Wklej mimo to"), new RectangleF(a.X, a.Bottom - bh, a.Width / 2 - 4 * s, bh), false, () => { ClosePanel(); Paste(scamText, true); }, true)); hots.Add(Chip("niewklejaj", Tx.T("Nie wklejaj"), new RectangleF(a.X + a.Width / 2 + 4 * s, a.Bottom - bh, a.Width / 2 - 4 * s, bh), true, () => { if (clips.Fresh != null) clipSeen = clips.Fresh.c; ClosePanel(); }, true));
    }

    /* ---------------- rysowanie ---------------- */
    protected override void OnPaint(PaintEventArgs e) {
        var g = e.Graphics; g.Clear(look.Bg); g.SmoothingMode = SmoothingMode.AntiAlias; g.TextRenderingHint = TextRenderingHint.ClearTypeGridFit; g.PixelOffsetMode = PixelOffsetMode.HighQuality;
        if (panel == null) foreach (var k in lay.Keys) DrawKey(g, k); foreach (var h in hots.ToArray()) h.Draw(g, h, down == h); foreach (var t in touches.Values) DrawTouch(g, t); if (panel == VoicePanel) DrawVoice(g);
        using (var p = new Pen(look.Line, 1)) g.DrawRectangle(p, 0, 0, Width - 1, Height - 1);
    }
    void DrawKey(Graphics g, Key k) {
        float gx = 2.6f * s, gy = (k.Small ? 2.4f : 3.4f) * s; var r = RectangleF.Inflate(k.R, -gx, -gy); bool dn = touches.Values.Any(t => t.Key == k && !t.Gliding && !t.Done), held = k.Code <= KeyMap.VK && Sender.Held.Contains((ushort)(KeyMap.VK - k.Code)); Look.Fill(g, r, 7 * s, dn ? look.Down : held ? look.Acc : k.Fn ? look.Fn : look.Key); var ink = held ? look.OnAcc : look.Ink;
        if (k.Icon != null) { float q = Math.Min(r.Height * .58f, (Big ? 32 : 27) * s); Look.Icon(g, k.Icon, new RectangleF(k.Cx - q / 2, k.Cy - q / 2, q, q), k.Code == KeyMap.SHIFT && shift > 0 ? look.Acc : ink); return; }
        string t = k.Letter && shift > 0 ? lang.Upper(k.Label) : k.Label; float size = k.Code == KeyMap.SPACE ? 13 : k.Small ? 13 : t.Length > 1 ? 16 : Math.Min(r.Height / s * .57f, Big ? 36 : 28); Txt(g, t, new RectangleF(r.X - 6 * s, r.Y + (k.Hint != "" && Prefs.On("hints") ? 2 * s : 0), r.Width + 12 * s, r.Height), size, k.Code == KeyMap.SPACE ? look.Soft : ink, Big && k.Letter);
        if (k.Hint != "" && Prefs.On("hints") && r.Height > 34 * s) Txt(g, k.Hint, new RectangleF(r.X, r.Y + 1 * s, r.Width - 3 * s, 14 * s), 11, look.Soft, false, StringAlignment.Far);
    }
    RectangleF Cell(Key k, int i) { float w = Math.Max(40 * s, Math.Min(58 * s, k.R.Width)), h = Math.Max(42 * s, Math.Min(56 * s, k.R.Height)); int dir = k.Cx > Width / 2f ? -1 : 1; float cx = Math.Max(w / 2 + 2, Math.Min(Width - w / 2 - 2, k.Cx)) + dir * (i % 5) * w; int n = (Math.Min(10, k.Alts.Length) - 1) / 5 + 1; float bs = Math.Max(k.R.Top - 3 * s, h * n + 2); return new RectangleF(cx - w / 2, bs - h * (i / 5 + 1), w, h); }
    void DrawTouch(Graphics g, Touch t) {
        if (t.Gliding) { var p = t.Trail.Skip(Math.Max(0, t.Trail.Count - 70)).ToArray(); if (p.Length > 1) using (var pen = new Pen(Color.FromArgb(170, look.Acc), 7 * s) { LineJoin = LineJoin.Round, StartCap = LineCap.Round, EndCap = LineCap.Round }) g.DrawLines(pen, p); return; }
        if (t.Done) return; if (t.Popup != null) { var b = Cell(t.Key, 0); for (int i = 1; i < t.Popup.Count; i++) b = RectangleF.Union(b, Cell(t.Key, i)); b.Inflate(2 * s, 2 * s); Look.Fill(g, b, 10 * s, look.Line); b.Inflate(-1.2f * s, -1.2f * s); Look.Fill(g, b, 9 * s, look.Key); for (int i = 0; i < t.Popup.Count; i++) { var r = Cell(t.Key, i); if (i == t.Sel) Look.Fill(g, r, 8 * s, look.Acc); string c = t.Popup[i].ToString(); Txt(g, shift > 0 ? lang.Upper(c) : c, r, 26, i == t.Sel ? look.OnAcc : look.Ink); } }
        else if (t.Key.Letter && Prefs.On("preview") && !secret) { float w = Math.Max(t.Key.R.Width * 1.15f, 46 * s), h = Math.Max(t.Key.R.Height, 48 * s); var r = new RectangleF(Math.Max(2, Math.Min(Width - w - 2, t.Key.Cx - w / 2)), Math.Max(1, t.Key.R.Top - h), w, h); Look.Fill(g, RectangleF.Inflate(r, 1.5f * s, 1.5f * s), 10 * s, look.Line); Look.Fill(g, r, 9 * s, look.Key); Txt(g, shift > 0 ? lang.Upper(t.Key.Label) : t.Key.Label, r, 30, look.Ink); }
    }

    /* ---------------- dotyk i mysz ---------------- */
    sealed class Touch { public Key Key; public float X0, Y0; public int T0 = Environment.TickCount, Rep, Steps; public bool Gliding, Done; public List<char> Popup; public int Sel; public readonly List<PointF> Trail = new List<PointF>(); }
    readonly Dictionary<int, Touch> touches = new Dictionary<int, Touch>(); Hot down; int downId, downT; bool downHeld; Point drag, dragAt; bool dragging;
    protected override void WndProc(ref Message m) {
        switch (m.Msg) {
            case 0x21: m.Result = (IntPtr)3; return; case 0x24B: m.Result = (IntPtr)3; return; // nie przejmujemy okna
            case 0x246: case 0x245: case 0x247: { int id = (int)((long)m.WParam & 0xFFFF); long l = (long)m.LParam; var p = PointToClient(new Point((short)(l & 0xFFFF), (short)(l >> 16 & 0xFFFF))); bool contact = ((long)m.WParam >> 16 & 4) != 0; if (m.Msg == 0x246) PDown(id, p); else if (m.Msg == 0x245) { if (contact) PMove(id, p); } else PUp(id, p); m.Result = IntPtr.Zero; return; }
            case 0x24C: { int id = (int)((long)m.WParam & 0xFFFF); if (touches.TryGetValue(id, out var t)) { t.Done = true; touches.Remove(id); } down = null; dragging = false; Invalidate(); break; }
            case 0x31D: try { ClipChanged(); } catch (ExternalException) { } break;
            case 0x7E: case 0x2E0: base.WndProc(ref m); BeginInvoke((Action)Refit); return;
        }
        base.WndProc(ref m);
    }
    public void PDown(int id, PointF p) {
        var h = hots.AsEnumerable().Reverse().FirstOrDefault(q => q.R.Contains(p)); if (h != null) { if (h.Id == "przenies") { if (Prefs.On("dock")) return; dragging = true; downId = id; drag = Cursor.Position; dragAt = Location; dragOff = p; return; } down = h; downId = id; downT = Environment.TickCount; downHeld = false; tick.Start(); Invalidate(); return; }
        if (panel == VoicePanel) { VoiceTap(p); return; } if (panel != null) return; foreach (var t in touches.Values.ToList()) if (!t.Done && !t.Gliding && t.Key.Code != KeyMap.SHIFT) Finish(t); if (touches.Values.Any(t => t.Gliding)) return;
        var k = lay.At(p.X, p.Y); if (k == null) return; var n = new Touch { Key = k, X0 = p.X, Y0 = p.Y }; touches[id] = n; if (Prefs.On("sound")) Click(); if (k.Letter) n.Trail.Add(p); if (k.Code == KeyMap.DEL) Back(); tick.Start(); Invalidate();
    }
    PointF dragOff;
    public void PMove(int id, PointF p) {
        if (dragging && id == downId) { Location = new Point((int)(Left + p.X - dragOff.X), (int)(Top + p.Y - dragOff.Y)); return; } if (!touches.TryGetValue(id, out var t) || t.Done) return; float dx = p.X - t.X0, dy = p.Y - t.Y0, u = t.Key.R.Width;
        if (t.Popup != null) { int bi = 0; float bd = 1e18f; float py = Math.Min(p.Y, p.Y >= t.Key.R.Top ? Cell(t.Key, 0).Y + Cell(t.Key, 0).Height / 2 : p.Y); for (int i = 0; i < t.Popup.Count; i++) { var r = Cell(t.Key, i); float x = r.X + r.Width / 2 - p.X, y = r.Y + r.Height / 2 - py, d = x * x + y * y; if (d < bd) { bd = d; bi = i; } } if (bi != t.Sel) { t.Sel = bi; Invalidate(); } return; }
        if (t.Key.Code == KeyMap.SPACE) { int st = (int)(dx / (13 * s)); if (st != t.Steps && (t.Steps != 0 || Math.Abs(dx) > 20 * s)) { Move(st - t.Steps); t.Steps = st; } }
        else if (t.Key.Code == KeyMap.DEL) { int st = (int)(-dx / (40 * s)); if (st > t.Steps && t.Steps < 90) { t.Rep = -1; DelWord(); t.Steps = st; } }
        else if (t.Key.Letter && mode == KeyMap.LETTERS && Prefs.On("glide") && !plain && Sender.Held.Count == 0) { var l = t.Trail[t.Trail.Count - 1]; if (Math.Abs(p.X - l.X) + Math.Abs(p.Y - l.Y) < 2 * s) return; t.Trail.Add(p); if (!t.Gliding && Math.Sqrt(dx * dx + dy * dy) > .85f * u) t.Gliding = true; if (t.Gliding) Invalidate(); }
        else if (t.Key.Code > 0 && Math.Sqrt(dx * dx + dy * dy) > .6f * u) { var n = lay.At(p.X, p.Y); if (n != t.Key && n.Code > 0) { t.Key = n; t.T0 = int.MaxValue / 2; Invalidate(); } }
    }
    public void PUp(int id, PointF p) {
        if (dragging && id == downId) { dragging = false; Prefs.Set("x", Left, false); Prefs.Set("y", Top, false); Relay(); return; }
        if (down != null && id == downId) { var h = down; down = null; Invalidate(); if (!downHeld && RectangleF.Inflate(h.R, 12 * s, 12 * s).Contains(p)) h.Act?.Invoke(); return; }
        if (touches.TryGetValue(id, out var t)) { if (!t.Done) { if (t.Gliding) PMove(id, p); Finish(t); } touches.Remove(id); Invalidate(); }
    }
    void Tick() {
        int now = Environment.TickCount; if (down != null && down.Hold != null && !downHeld && now - downT > 480) { downHeld = true; down.Hold(); }
        foreach (var t in touches.Values.ToList()) { if (t.Done || t.Gliding) continue; int el = now - t.T0; if (t.Key.Code == KeyMap.DEL) { if (t.Rep >= 0 && t.Steps == 0 | t.Steps == 99 && el > 420) { int n = (el - 420) / 55; while (t.Rep <= n && t.Rep < 14) { Back(); t.Rep++; } if (t.Rep >= 14 && (el - 420 - 14 * 55) / 190 > t.Rep - 14) { DelWord(); t.Rep++; } t.Steps = 99; } } else if (t.Key.Code == KeyMap.SPACE) { if (el > 600 && t.Steps == 0) { t.Done = true; NextLang(); } } else if (t.Popup == null && t.Key.Alts != "" && el > 330) { t.Popup = t.Key.Alts.Take(10).ToList(); Invalidate(); } }
        if (touches.Count == 0 && down == null) tick.Stop();
    }
    void Finish(Touch t) {
        t.Done = true; var k = t.Key; if (t.Gliding) { var q = t.Trail.Select(p => lay.Unit(p.X, p.Y)).ToArray(); Glide(q.Select(p => p.X).ToArray(), q.Select(p => p.Y).ToArray()); }
        else if (t.Popup != null) { char c = t.Popup[t.Sel]; if (char.IsLetter(c)) { string u = shift > 0 ? lang.Upper(c.ToString()) : c.ToString(); if (u.Length == 1) Char(u[0], new Tap(lay.Geo.X(c), lay.Geo.Y(c), u[0], true)); else { FinishWord(' '); Out(u); } } else Char(c, null); }
        else if (k.Letter) { char c = shift > 0 ? lang.Upper(k.Label)[0] : k.Label[0]; var q = lay.Unit(t.X0, t.Y0); Char(c, new Tap(q.X, q.Y, c)); }
        else if (k.Code > 0) Char((char)k.Code, null); else if (k.Code == KeyMap.SPACE) { if (t.Steps == 0) Space(); } else if (k.Code != KeyMap.DEL) Code(k.Code);
    }
    new static void Click() { try { Native.PlaySound(@"C:\Windows\Media\Windows Navigation Start.wav", IntPtr.Zero, 0x20003); } catch { } }
}
}

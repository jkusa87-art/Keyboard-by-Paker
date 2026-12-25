using System; using System.Collections.Generic; using System.Drawing; using System.Linq; using System.Text; using System.Text.RegularExpressions; using System.Threading; using System.Threading.Tasks; using System.Windows.Forms; using PakerKeyboard.Core;
namespace PakerKeyboard {
/// <summary>Pisanie: pamięta, co sama wpisała od ostatniej zmiany pola, i na tej podstawie poprawia i podpowiada.</summary>
sealed partial class KeyboardForm {
    readonly StringBuilder buf = new StringBuilder(); bool sure; // tekst przed kursorem; sure = znamy go od początku pola
    readonly StringBuilder comp = new StringBuilder(); readonly List<Tap> taps = new List<Tap>(); List<string> glided; Engine.Answer answer; Task<Engine.Answer> job; int gen; string prev = ""; bool start; string undoWas, undoNow; int spaceAt = -9999;

    void Out(string t, int back = 0) { if (back > 0) buf.Length = Math.Max(0, buf.Length - back); buf.Append(t); if (buf.Length > 1500) { buf.Remove(0, buf.Length - 600); sure = false; } Sender.Swap(back, t); }
    void ResetWord() { comp.Length = 0; taps.Clear(); glided = null; answer = null; job = null; gen++; }
    string Before(int n) => buf.ToString(Math.Max(0, buf.Length - n), Math.Min(n, buf.Length));
    static bool Lt(char c) => char.IsLetter(c) || c == '\'' || c == '-';
    void Context() { string b = Before(80).TrimEnd(' '); prev = ""; if (b.Length == 0) { start = sure; return; } char l = b[b.Length - 1]; start = ".!?…\n".IndexOf(l) >= 0; if (!start && Lt(l)) { int i = b.Length; while (i > 0 && Lt(b[i - 1])) i--; prev = b.Substring(i); } }
    void Caps() { if (shift == 2 || manual) return; int want = 0; if (Prefs.On("caps") && !plain && comp.Length == 0) { string b = Before(20), t = b.TrimEnd(' '); if (t.Length == 0 ? sure : t[t.Length - 1] == '\n' || ".!?…".IndexOf(t[t.Length - 1]) >= 0 && t.Length < b.Length) want = 1; } if (want != shift) { shift = want; Relay(); } }
    void ShiftUsed() { manual = false; if (shift == 1) { shift = 0; Relay(); } }

    /// <summary>Kursor trafił gdzie indziej: zaczynamy od nowa, a tekst przed kursorem dopowie Focuser, jeśli program go udostępnia.</summary>
    public void FieldReset() { ResetWord(); buf.Length = 0; sure = false; undoNow = null; auto = false; warn = null; manual = false; secret = plain = false; if (panel == null) { Caps(); Fresh(); } }
    public void FieldInfo(Focuser.Info i) { if (comp.Length > 0 || !Visible) return; bool was = secret; secret = i.Secret; plain = i.Secret || i.Plain; if (i.Before != null && buf.Length == 0) { buf.Append(i.Before); sure = i.Whole; } if (secret != was || panel == null) { Caps(); Fresh(); } }

    void Char(char ch, Tap? tap) {
        undoNow = null; if (warn != null) { warn = null; sm = Sm.Tools; } if (panel != null && panel != VoicePanel) ClosePanel();
        if (Sender.Held.Count > 0) { FinishWord('\0'); Combo(ch); return; }
        if (tap != null && !plain) {
            if (glided != null) { Accept(); Out(" "); } if (comp.Length == 0) { Context(); if (buf.Length > 0 && char.IsLetterOrDigit(buf[buf.Length - 1])) { Out(ch.ToString()); ShiftUsed(); return; } }
            comp.Append(ch); taps.Add(tap.Value); Out(ch.ToString()); ShiftUsed(); Ask(); return;
        }
        if (ch == '\'' && comp.Length > 0 && glided == null) { comp.Append(ch); Out("'"); return; }
        if (comp.Length > 0) FinishWord(ch); if (auto && ".,!?;:)…".IndexOf(ch) >= 0 && buf.Length > 0 && buf[buf.Length - 1] == ' ') { Out(ch == ')' || plain ? ch.ToString() : ch + " ", 1); auto = ch != ')' && !plain; } else { Out(ch.ToString()); auto = false; }
        ShiftUsed(); if (mode == KeyMap.SYMBOLS && ch == '\'') mode = KeyMap.LETTERS; Caps(); Fresh(); if (char.IsDigit(ch)) Leak();
    }
    void Ask() {
        var e = Store.Engine; int g = ++gen; answer = null; if (e == null || comp.Length == 0 || !Prefs.On("suggest") && Prefs.Int("fix") == 0) { words = new List<string> { comp.ToString() }; best = -1; sm = Sm.Words; Relay(); return; }
        var t = taps.ToList(); string p = prev; bool st = start; var f = (Engine.Fix)Prefs.Int("fix"); var src = new TaskCompletionSource<Engine.Answer>(); job = src.Task;
        Store.Do(() => { Engine.Answer a = null; try { if (g == gen) a = e.Suggest(t, p, st, f); } finally { src.TrySetResult(a); } if (a != null) BeginInvoke((Action)(() => { if (g == gen) { answer = a; ShowAnswer(a); } })); });
    }
    static string Short(string w) => Prefs.Shortcuts.Where(p => p.Key.Equals(w, StringComparison.OrdinalIgnoreCase)).Select(p => p.Value).FirstOrDefault();
    void ShowAnswer(Engine.Answer a) { string typed = comp.ToString(), sh = Short(typed); var l = new List<string>(); if (sh != null) l.Add(sh); if (a.FixTo != null && sh == null) { l.Add(typed); l.Add(a.FixTo); l.AddRange(a.Words.Where(w => w != a.FixTo)); } else { if (sh == null) l.Add(typed); l.AddRange(a.Words); } words = Prefs.On("suggest") ? l : l.Take(2).ToList(); best = sh != null ? 0 : a.FixTo != null ? 1 : -1; sm = Sm.Words; toolsByUser = false; Relay(); }
    /// <summary>Zatwierdza słowo, w razie potrzeby poprawione; w programie zmienia tylko tę część, która się różni.</summary>
    void FinishWord(char sep) {
        if (comp.Length == 0) return; string typed = comp.ToString(); if (glided != null) { Learn(typed); ResetWord(); return; } var a = answer; if (a == null && job != null) try { if (job.Wait(400)) a = job.Result; } catch { }
        string sh = sep == ' ' || sep == '\n' ? Short(typed) : null, o = sep == '\0' ? typed : sh ?? a?.FixTo ?? typed; Replace(typed, o); ResetWord(); if (o != typed) { undoWas = typed; undoNow = o + sep; } if (sh == null) Learn(o);
    }
    void Replace(string old, string now) { int c = 0; while (c < old.Length && c < now.Length && old[c] == now[c]) c++; if (c > 0 && c < old.Length && char.IsHighSurrogate(old[c - 1])) c--; if (old != now) Out(now.Substring(c), old.Length - c); }
    void Learn(string w) { if (plain || !Prefs.On("learn") || !w.All(Lt)) return; var e = Store.Engine; string p = prev; bool st = start; Store.Do(() => e?.Learn(p, st, w)); }
    void Accept() { if (comp.Length == 0) return; Learn(comp.ToString()); ResetWord(); }

    void Code(int code) {
        if (warn != null) { warn = null; sm = Sm.Tools; }
        if (code <= KeyMap.VK) { ushort vk = (ushort)(KeyMap.VK - code); if (vk == 0x11 || vk == 0x12 || vk == 0x5B) { if (!Sender.Held.Remove(vk)) Sender.Held.Add(vk); Invalidate(); return; } FinishWord('\0'); Sender.Press(vk); FieldReset(); Focuser.Ask(300); Invalidate(); return; }
        switch (code) {
            case KeyMap.SPACE: Space(); break; case KeyMap.DEL: Back(); break; case KeyMap.ENTER: if (Sender.Held.Count > 0) { Sender.Press(0x0D); break; } FinishWord('\n'); undoNow = null; auto = false; Out("\n"); Focuser.Ask(400); Caps(); Fresh(); break;
            case KeyMap.SHIFT: { int n = Environment.TickCount; shift = shift == 2 ? 0 : n - shiftT < 380 ? 2 : shift == 1 ? 0 : 1; manual = shift != 0; shiftT = n; if (glided != null && Store.Engine != null) { string old = comp.ToString(), w = Store.Engine.Cased(lang.Lower(old), shift); Replace(old, w); comp.Length = 0; comp.Append(w); glided = glided.Select(x => Store.Engine.Cased(lang.Lower(x), shift)).ToList(); words = glided; } Relay(); break; }
            case KeyMap.SYM: mode = KeyMap.SYMBOLS; Relay(); break; case KeyMap.SYM2: mode = KeyMap.MORE; Relay(); break; case KeyMap.ABC: mode = KeyMap.LETTERS; Relay(); break; case KeyMap.EMOJI: Emoji(); break; case KeyMap.LANG: NextLang(); break;
        }
    }
    int shiftT = -9999; static readonly string[] QW = { "QWERTYUIOP", "ASDFGHJKL", "ZXCVBNM" };
    /// <summary>Ctrl, Alt lub Win z następnym klawiszem, np. Ctrl + C.</summary>
    void Combo(char ch) { char c = char.ToUpperInvariant(ch); ushort vk = c >= 'A' && c <= 'Z' || c >= '0' && c <= '9' ? c : (ushort)0; if (vk == 0) for (int r = 0; r < 3; r++) { int i = lang.Rows[r].IndexOf(char.ToLowerInvariant(ch)); if (i >= 0 && i < QW[r].Length) vk = QW[r][i]; } if (vk == 0) { Sender.Held.Clear(); Out(ch.ToString()); return; } Sender.Press(vk); FieldReset(); Focuser.Ask(300); Invalidate(); }
    void Space() {
        if (Sender.Held.Count > 0) { Sender.Press(0x20); FieldReset(); return; } int n = Environment.TickCount; string b = Before(2);
        if (comp.Length > 0) { FinishWord(' '); Out(" "); auto = false; } else if (auto) { auto = false; if (!b.EndsWith(" ")) Out(" "); }
        else if (Prefs.On("dots") && !plain && n - spaceAt < 1100 && b.Length == 2 && b[1] == ' ' && char.IsLetterOrDigit(b[0])) { Out(". ", 1); spaceAt = -9999; Caps(); Fresh(); return; } else Out(" ");
        spaceAt = n; if (mode != KeyMap.LETTERS) { mode = KeyMap.LETTERS; Relay(); } Caps(); Fresh();
    }
    void Back() {
        if (Sender.Held.Count > 0) { Sender.Press(8); FieldReset(); return; } string was = undoWas, now = undoNow; undoNow = null; auto = false;
        if (now != null && comp.Length == 0 && buf.ToString().EndsWith(now, StringComparison.Ordinal)) { string w = was; int c = 0; while (c < w.Length && c < now.Length && w[c] == now[c]) c++; Out(w.Substring(c) + " ", now.Length - c); if (Short(w) == null) { var e = Store.Engine; bool l = Prefs.On("learn") && !plain; Store.Do(() => { e?.Main.Own.KeepAsIs(w); if (l) e?.Main.Own.Add(w); }); } Fresh(); return; }
        if (glided != null) { Out("", comp.Length); ResetWord(); Caps(); Fresh(); return; }
        if (comp.Length > 0) { char c = comp[comp.Length - 1]; comp.Length--; if (char.IsLetter(c) && taps.Count > 0) taps.RemoveAt(taps.Count - 1); Out("", 1); if (comp.Length == 0) { ResetWord(); Caps(); Fresh(); } else Ask(); return; }
        if (buf.Length > 0) buf.Length--; else sure = false; Sender.Swap(1, ""); Caps(); Fresh();
    }
    void DelWord() { undoNow = null; auto = false; if (comp.Length > 0) { Out("", comp.Length); ResetWord(); } else if (buf.Length == 0) Sender.Press(8, 0x11); else { int i = buf.Length; while (i > 0 && char.IsWhiteSpace(buf[i - 1])) i--; if (i > 0 && !char.IsLetterOrDigit(buf[i - 1])) i--; else while (i > 0 && (char.IsLetterOrDigit(buf[i - 1]) || buf[i - 1] == '\'')) i--; Out("", buf.Length - i); } Caps(); Fresh(); }
    new void Move(int st) { Accept(); undoNow = null; auto = false; for (int i = 0; i < Math.Abs(st); i++) Sender.Press((ushort)(st < 0 ? 0x25 : 0x27)); buf.Length = 0; sure = false; Focuser.Ask(250); Fresh(); }
    void Glide(float[] x, float[] y) {
        undoNow = null; if (warn != null) { warn = null; sm = Sm.Tools; } var e = Store.Engine; if (e == null || plain) return; int st = shift; if (comp.Length > 0) { FinishWord(' '); Out(" "); } else if (buf.Length > 0 && (char.IsLetterOrDigit(buf[buf.Length - 1]) || ".,!?;:)".IndexOf(buf[buf.Length - 1]) >= 0)) Out(" ");
        undoNow = null; Context(); string p = prev; bool s0 = start; int g = ++gen; var src = new TaskCompletionSource<List<string>>(); Store.Do(() => { List<string> r = null; try { r = e.Glide(x, y, x.Length, p, s0, st); } finally { src.TrySetResult(r ?? new List<string>()); } }); var l = src.Task.Wait(1200) ? src.Task.Result : new List<string>(); if (l.Count == 0) return;
        comp.Append(l[0]); glided = l; Out(l[0]); ShiftUsed(); auto = false; words = l; best = 0; sm = Sm.Words; toolsByUser = false; Relay();
    }
    void NextLang() { Accept(); var l = Prefs.Langs; if (l.Count < 2) return; Prefs.Active = l[(l.IndexOf(Prefs.Active) + 1) % l.Count]; }
    void Emoji() { Accept(); Sender.Press(0xBE, 0x5B); FieldReset(); } // systemowe okno emoji (Win + kropka)

    void Pick(string w) {
        undoNow = null; string typed = comp.ToString(); if (glided != null) { if (w == typed) { Accept(); Out(" "); auto = true; Caps(); Fresh(); return; } Replace(typed, w); comp.Length = 0; comp.Append(w); words = glided; best = glided.IndexOf(w); Relay(); return; }
        if (comp.Length > 0) { Replace(typed, w); Out(" "); ResetWord(); if (Short(typed) != w) { if (w == typed && Prefs.On("learn")) { var e = Store.Engine; Store.Do(() => { if (e != null && !e.Known(w)) { e.Main.Own.Add(w); e.Main.Own.KeepAsIs(w); } }); } Learn(w); } }
        else { Context(); Out((buf.Length > 0 && !char.IsWhiteSpace(buf[buf.Length - 1]) && "([„\"'/-".IndexOf(buf[buf.Length - 1]) < 0 ? " " : "") + w + " "); Learn(w); } auto = true; Caps(); Fresh();
    }
    /// <summary>Gdy nic nie jest wpisywane: następne słowa, świeży schowek albo przyciski.</summary>
    void Fresh() {
        if (comp.Length > 0 || !Visible) return; if (warn != null) { sm = Sm.Warn; Relay(); return; } if (secret) { note = Tx.T("Pole hasła: klawiatura niczego tu nie zapamiętuje"); sm = Sm.Note; Relay(); return; } if (panel != null) { sm = Sm.Tools; words = new List<string>(); Relay(); return; }
        var c = clips.Fresh; if (c != null && c.c != clipSeen && buf.Length == 0) { sm = Sm.Paste; Relay(); return; } words = new List<string>(); sm = Sm.Tools; toolsByUser = false; var e = Store.Engine; if (plain || e == null || !Prefs.On("suggest")) { Relay(); return; } Context(); if (buf.Length == 0 || char.IsLetterOrDigit(buf[buf.Length - 1]) || prev.Length == 0 && !start) { Relay(); return; } string p = prev; bool st = start; int g = gen;
        Store.Do(() => { var l = e.Next(p, st); BeginInvoke((Action)(() => { if (g != gen || comp.Length > 0 || warn != null || panel != null) return; if (l.Count > 0) { words = l; best = -1; sm = Sm.Words; } Relay(); })); });
    }
    string leakSeen; void Leak() { if (!Prefs.On("scam") || plain) return; string b = Before(160), k = Scam.Leaking(b); if (k == null) return; string id = k + b.Substring(Math.Max(0, b.Length - 20)); if (id == leakSeen) return; leakSeen = id; warn = k; sm = Sm.Warn; Relay(); }

    /* ---------------- schowek ---------------- */
    static readonly uint NOHIST = Reg("ExcludeClipboardContentFromMonitorProcessing"), NOVIEW = Reg("Clipboard Viewer Ignore"); static uint Reg(string s) { try { return Native.RegisterClipboardFormat(s); } catch { return 0; } } string ownClip;
    void ClipChanged() { if (Native.IsClipboardFormatAvailable(NOHIST) || Native.IsClipboardFormatAvailable(NOVIEW) || !Clipboard.ContainsText()) return; string t = Clipboard.GetText(); if (string.IsNullOrWhiteSpace(t) || t.Length > 20000 || t == ownClip || secret) return; clips.Add(t, Prefs.On("clip")); clipWarn = null; warn = null; var sc = Store.Scam; if (Prefs.On("scam") && sc != null) Store.Do(() => { var k = sc.Check(t); BeginInvoke((Action)(() => { clipWarn = k; Fresh(); })); }); else Fresh(); }
    void Paste(string t, bool ok = false) {
        var sc = Store.Scam; if (!ok && Prefs.On("scam") && sc != null) { string k = null; var e = new ManualResetEventSlim(); Store.Do(() => { try { k = sc.Check(t); } finally { e.Set(); } }); e.Wait(600); if (k != null) { scamText = t; scamKind = k; panel = ScamPanel; sm = Sm.Tools; Relay(); return; } }
        Accept(); undoNow = null; if (clips.Fresh != null) clipSeen = clips.Fresh.c; if (t.Length < 300 && t.IndexOf('\n') < 0) Out(t); else { ownClip = t; try { Clipboard.SetText(t); } catch { } Sender.Press(0x56, 0x11); buf.Append(t.Length > 300 ? t.Substring(t.Length - 300) : t); } auto = false; Fresh();
    }

    /* ---------------- dyktowanie ---------------- */
    Voice voice; string vState = "", vHeard = ""; float vLevel;
    void Voice() { if (panel == VoicePanel) { ClosePanel(); return; } if (secret) return; Accept(); if (!Prefs.Offline || !Model.Ready || !Model.Langs.Contains(lang.Code)) { Sender.Press(0x48, 0x5B); return; } vHeard = ""; vLevel = 0; Toggle(VoicePanel); if (voice == null) voice = new Voice(); voice.Start(t => On(() => Spoken(t)), t => On(() => { vState = t; Invalidate(); }), t => On(() => { vHeard = t; Invalidate(); }), l => On(() => { vLevel = vLevel * .6f + l * .4f; Invalidate(); }), () => On(() => { if (panel == VoicePanel) ClosePanel(); })); }
    void On(Action a) { if (IsHandleCreated) BeginInvoke(a); }
    void StopVoice() { voice?.Stop(); }
    void VoicePanel() { hots.RemoveAll(h => h.Panel); float bw = 72 * s, y = Height - 52 * s, x = Width / 2f - 2.5f * bw; foreach (var t in new[] { ",", ".", "?", "↵" }) { var c = t; hots.Add(Chip("znak" + c, c, new RectangleF(x + 3 * s, y, bw - 6 * s, 42 * s), false, () => { if (c == "↵") Out("\n"); else Char(c[0], null); }, true)); x += bw; } hots.Add(IconHot("cofnij", "back", new RectangleF(x, y, bw, 42 * s), DelWord, look.Ink, true)); }
    float VR => Math.Min(52 * s, (Height - StripH) * .22f);
    void DrawVoice(Graphics g) { float cy = Height - 52 * s - VR * 1.35f - 6 * s; Txt(g, vState, new RectangleF(10 * s, StripH + 2 * s, Width - 20 * s, 30 * s), 17, look.Ink, true); Txt(g, vHeard, new RectangleF(10 * s, StripH + 32 * s, Width - 20 * s, Math.Max(18 * s, cy - VR * 1.3f - StripH - 34 * s)), 14, look.Soft); float r = VR * (1 + .35f * vLevel); using (var b = new SolidBrush(Color.FromArgb(60, look.Acc))) g.FillEllipse(b, Width / 2f - r, cy - r, 2 * r, 2 * r); using (var b = new SolidBrush(look.Acc)) g.FillEllipse(b, Width / 2f - VR * .85f, cy - VR * .85f, VR * 1.7f, VR * 1.7f); Look.Icon(g, "stop", new RectangleF(Width / 2f - VR * .45f, cy - VR * .45f, VR * .9f, VR * .9f), look.OnAcc); }
    void VoiceTap(PointF p) { float cy = Height - 52 * s - VR * 1.35f - 6 * s; if (Math.Abs(p.X - Width / 2f) < VR * 1.2f && Math.Abs(p.Y - cy) < VR * 1.2f) ClosePanel(); }
    void Spoken(string t) { t = t.Trim(); if (t == "") return; string b = Before(3), e = b.TrimEnd(' '); if (e == "" ? sure : ".!?\n".IndexOf(e[e.Length - 1]) >= 0) t = lang.Cap(t); Out((b.Length > 0 && !char.IsWhiteSpace(b[b.Length - 1]) ? " " : "") + t + " "); auto = true; }
}
}

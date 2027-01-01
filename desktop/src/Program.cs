using System; using System.Collections.Generic; using System.Diagnostics; using System.Drawing; using System.IO; using System.Linq; using System.Reflection; using System.Runtime.InteropServices; using System.Threading; using System.Windows.Forms; using Microsoft.Web.WebView2.Core; using Microsoft.Web.WebView2.WinForms; using PakerKeyboard.Core;
namespace PakerKeyboard {
/// <summary>Okno ustawień: ta sama strona co na Androidzie (folder shared), pokazana przez WebView2 z Windows.</summary>
sealed class SettingsForm : Form {
    readonly WebView2 web = new WebView2 { Dock = DockStyle.Fill }; readonly System.Windows.Forms.Timer t = new System.Windows.Forms.Timer { Interval = 700 }; string last = ""; readonly KeyboardForm kb; public static string TestLog; bool ready;
    public SettingsForm(KeyboardForm k) { kb = k; Text = Tx.T("Klawiatura i Dyktowanie by Paker"); Icon = Icon.ExtractAssociatedIcon(Application.ExecutablePath); float s = Native.Scale(Handle); ClientSize = new Size((int)(620 * s), (int)(720 * s)); var wa = Screen.PrimaryScreen.WorkingArea; Height = Math.Min(Height, wa.Height); MinimumSize = new Size((int)(400 * s), (int)(480 * s)); StartPosition = FormStartPosition.CenterScreen; BackColor = ColorTranslator.FromHtml(Prefs.Dark ? "#0B101B" : "#F6F7FA"); Bar(); Controls.Add(web); Shown += (o, e) => Activate(); Load += async (o, e) => await Init(); t.Tick += (o, e) => Push(); FormClosed += (o, e) => { t.Stop(); web.Dispose(); }; }
    void Bar() { try { int v = Prefs.Dark ? 1 : 0; Native.DwmSetWindowAttribute(Handle, 20, ref v, 4); } catch { } }
    async System.Threading.Tasks.Task Init() {
        try { var env = await CoreWebView2Environment.CreateAsync(null, Path.Combine(Prefs.Home, "okno")); await web.EnsureCoreWebView2Async(env); } catch (Exception e) { Store.Log("okno: " + e.Message); if (MessageBox.Show(this, Tx.T("Okno ustawień potrzebuje składnika Microsoft WebView2. Otworzyć stronę pobierania?"), Text, MessageBoxButtons.YesNo) == DialogResult.Yes) Bridge.Go("https://go.microsoft.com/fwlink/p/?LinkId=2124703"); Close(); return; }
        var c = web.CoreWebView2; c.ContextMenuRequested += (o, e) => { if (!e.ContextMenuTarget.IsEditable) e.Handled = true; }; c.Settings.IsStatusBarEnabled = false; c.Settings.AreDevToolsEnabled = TestLog != null; c.SetVirtualHostNameToFolderMapping("ui.paker", Path.Combine(Prefs.App, "dane", "ui"), CoreWebView2HostResourceAccessKind.Allow); c.AddHostObjectToScript("p", new Bridge(this, kb));
        await c.AddScriptToExecuteOnDocumentCreatedAsync("(()=>{if(location.hostname!=='ui.paker')return;const p=chrome.webview.hostObjects.sync.p;window.PakerPC=true;window.PakerAndroid={state:()=>p.State(),version:()=>p.Version(),openUrl:u=>p.OpenUrl(u),setLang:l=>p.SetLang(l),setTheme:t=>p.SetTheme(t),learned:l=>p.Learned(l),cmd:(n,a)=>p.Cmd(n,String(a))}})()");
        c.NavigationStarting += (o, e) => { if (!e.Uri.StartsWith("https://ui.paker/")) { e.Cancel = true; Bridge.Go(e.Uri); } }; c.NewWindowRequested += (o, e) => { e.Handled = true; Bridge.Go(e.Uri); }; c.NavigationCompleted += (o, e) => { ready = true; t.Start(); }; c.Navigate("https://ui.paker/index.html");
    }
    public void Push() { if (!ready || web.CoreWebView2 == null) return; string s = Bridge.StateJson(); if (s == last) return; last = s; web.CoreWebView2.ExecuteScriptAsync("window.PakerKeys&&PakerKeys.state(" + s + ")"); Text = Tx.T("Klawiatura i Dyktowanie by Paker"); Bar(); }
    public async void Eval(string js, Action<string> done) { while (!ready) await System.Threading.Tasks.Task.Delay(200); done(await web.CoreWebView2.ExecuteScriptAsync(js)); }
}
[ClassInterface(ClassInterfaceType.AutoDual)] [ComVisible(true)]
public sealed class Bridge {
    readonly SettingsForm f; readonly KeyboardForm kb; internal Bridge(SettingsForm s, KeyboardForm k) { f = s; kb = k; }
    internal static void Go(string u) { if (u.StartsWith("https://") || u.StartsWith("mailto:")) try { Process.Start(new ProcessStartInfo(u) { UseShellExecute = true }); } catch { } }
    internal static string StateJson() { var p = new Dictionary<string, object>(); foreach (var k in Prefs.BOOL.Keys) p[k] = Prefs.On(k); foreach (var k in Prefs.INT.Keys) p[k] = Prefs.Int(k); p["autostart"] = Prefs.Auto; return Prefs.Json.Serialize(new Dictionary<string, object> { ["pc"] = true, ["enabled"] = true, ["chosen"] = true, ["mic"] = true, ["p"] = p, ["voice"] = Prefs.Str("voice", "system"), ["langs"] = Prefs.Langs, ["active"] = Prefs.Active, ["model"] = Model.State(), ["wide"] = false, ["all"] = Lang.All.Select(l => new[] { l.Code, l.Name }).ToArray(), ["voiceLangs"] = Model.Langs.ToArray(), ["short"] = Prefs.Shortcuts.Select(s => new Dictionary<string, string> { ["k"] = s.Key, ["t"] = s.Value }).ToArray() }); }
    public string State() => StateJson(); public string Version() => Program.Version; public void OpenUrl(string u) => Go(u);
    public void SetLang(string l) { if (Prefs.Str("lang") != l) Prefs.Set("lang", l, false); Tx.Load(); kb.BeginInvoke((Action)kb.Refit); Program.Menu(); }
    public void SetTheme(string t) { if (Prefs.Str("theme", "system") != t) Prefs.Set("theme", t); }
    public string Learned(string l) => Prefs.Json.Serialize(Store.Own(l, o => o.List()) ?? new List<string>());
    public void Cmd(string n, string a) {
        string[] kv = a.Split(new[] { ':' }, 2);
        switch (n) {
            case "bool": if (kv[0] == "autostart") Prefs.Auto = kv[1] == "1"; else if (Prefs.BOOL.ContainsKey(kv[0])) Prefs.Set(kv[0], kv[1] == "1"); break; case "int": if (Prefs.INT.ContainsKey(kv[0])) Prefs.Set(kv[0], int.Parse(kv[1])); break;
            case "voice": Prefs.Set("voice", a == "offline" ? "offline" : "system"); break; case "langs": { var l = a.Split(',').Where(c => Lang.All.Any(x => x.Code == c)).ToList(); if (l.Count > 0) Prefs.Langs = l; break; }
            case "model": if (a == "remove") { Model.Remove(); Prefs.Set("voice", "system"); } else Model.Download(); break; case "short": Prefs.Set("shortcuts", a); break; case "unlearn": Store.Own(kv[0], o => { o.Forget(kv[1]); return 0; }); break; case "clear": Store.Own(a, o => { o.Clear(); return 0; }); break; case "show": kb.BeginInvoke((Action)kb.Open); break;
        } f.BeginInvoke((Action)f.Push);
    }
}
static class Program {
    public static string Version => Assembly.GetExecutingAssembly().GetName().Version.ToString(3); static NotifyIcon tray; static SettingsForm set; static KeyboardForm kb; static uint msg; static Focuser fo; static Listener ear;
    sealed class Listener : NativeWindow { public Listener() { CreateHandle(new CreateParams { Caption = "PakerKeyboardListener" }); } protected override void WndProc(ref Message m) { if (msg != 0 && m.Msg == msg) { if ((int)m.WParam == 1) Settings(); else if ((int)m.WParam == 2) Quit(); else kb.Open(); } base.WndProc(ref m); } }
    public static void Settings() { if (set == null || set.IsDisposed) { set = new SettingsForm(kb); set.Show(); } else { if (set.WindowState == FormWindowState.Minimized) set.WindowState = FormWindowState.Normal; set.Activate(); } }
    static void Quit() { tray.Visible = false; Store.Save(); Store.Do(() => Environment.Exit(0)); }
    public static void Menu() { if (tray == null) return; kb.BeginInvoke((Action)(() => { var m = new ContextMenuStrip { Font = new Font("Segoe UI", 10.5f) }; m.Items.Add(Tx.T("Pokaż klawiaturę"), null, (o, e) => kb.Open()); m.Items.Add(Tx.T("Ustawienia"), null, (o, e) => Settings()); m.Items.Add(new ToolStripSeparator()); m.Items.Add(Tx.T("Zakończ"), null, (o, e) => Quit()); var old = tray.ContextMenuStrip; tray.ContextMenuStrip = m; tray.Text = Tx.T("Klawiatura i Dyktowanie by Paker"); })); }
    [STAThread] static void Main(string[] a) {
        msg = Native.RegisterWindowMessage("PakerKeyboard.Pokaz"); int w = a.Contains("/ustawienia") ? 1 : a.Contains("/zakoncz") ? 2 : 0; if (a.Contains("/mowa")) { Prefs.Load(); var b = File.ReadAllBytes(a[1]); var f = new float[b.Length / 2]; for (int i = 0; i < f.Length; i++) f[i] = BitConverter.ToInt16(b, 2 * i) / 32768f; File.WriteAllText(a[2], Voice.Decode(f)); return; }
        using (var one = new Mutex(true, "PakerKeyboard", out bool first)) {
            if (!first) { Native.PostMessage(new IntPtr(0xFFFF), msg, (IntPtr)w, IntPtr.Zero); return; } if (w == 2) return;
            Native.EnableMouseInPointer(true); Application.EnableVisualStyles(); Application.SetCompatibleTextRenderingDefault(false); Application.ThreadException += (o, e) => Store.Log("błąd: " + e.Exception); Prefs.Load(); Tx.Load(); bool fresh = Prefs.Get("first") == null; if (fresh) { Prefs.Set("first", Version, false); Prefs.Auto = true; }
            kb = new KeyboardForm { OpenSettings = Settings, TestLog = Environment.GetEnvironmentVariable("PAKER_TEST_LOG") }; var h = kb.Handle; ear = new Listener(); fo = new Focuser(kb); SettingsForm.TestLog = kb.TestLog;
            tray = new NotifyIcon { Icon = Icon.ExtractAssociatedIcon(Application.ExecutablePath), Visible = true }; tray.MouseClick += (o, e) => { if (e.Button == MouseButtons.Left) { if (kb.Visible) kb.Shut(); else kb.Open(); } }; Menu(); if (fresh || w == 1) Settings(); if (!a.Contains("/tlo") && !fresh || a.Contains("/pokaz")) kb.Open(); Store.Open(Prefs.Active, null, () => { });
            Application.Run();
        }
    }
}
}

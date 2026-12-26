using System; using System.Collections; using System.Collections.Generic; using System.Globalization; using System.IO; using System.Linq; using System.Text; using System.Web.Script.Serialization; using Microsoft.Win32; using PakerKeyboard.Core;
namespace PakerKeyboard {
/// <summary>Ustawienia: plik w folderze użytkownika (AppData), bez rejestru.</summary>
public static class Prefs {
    public static readonly string Home = Environment.GetEnvironmentVariable("PAKER_KLAWIATURA") ?? Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "Paker", "Klawiatura");
    public static readonly string App = AppDomain.CurrentDomain.BaseDirectory; static string FileName => Path.Combine(Home, "ustawienia.json");
    public static readonly Dictionary<string, bool> BOOL = new Dictionary<string, bool> { ["glide"] = true, ["suggest"] = true, ["caps"] = true, ["dots"] = true, ["learn"] = true, ["scam"] = true, ["both"] = true, ["clip"] = true, ["numbers"] = false, ["split"] = false, ["haptic"] = false, ["sound"] = false, ["hints"] = false, ["preview"] = true, ["pc"] = true, ["touch"] = true, ["dock"] = false };
    public static readonly Dictionary<string, int> INT = new Dictionary<string, int> { ["fix"] = 2, ["size"] = 1, ["hand"] = 0 };
    static Dictionary<string, object> d = new Dictionary<string, object>(); public static event Action Changed; public static readonly JavaScriptSerializer Json = new JavaScriptSerializer { MaxJsonLength = 50000000 };
    public static void Load() { Directory.CreateDirectory(Home); try { d = Json.Deserialize<Dictionary<string, object>>(File.ReadAllText(FileName)) ?? d; } catch { } }
    public static object Get(string k) => d.TryGetValue(k, out var v) ? v : null;
    public static void Set(string k, object v, bool tell = true) { if (v == null) d.Remove(k); else d[k] = v; try { File.WriteAllText(FileName + ".tmp", Json.Serialize(d)); if (File.Exists(FileName)) File.Replace(FileName + ".tmp", FileName, null); else File.Move(FileName + ".tmp", FileName); } catch { } if (tell) Changed?.Invoke(); }
    public static bool On(string k) => Get(k) is bool b ? b : BOOL[k]; public static int Int(string k) => Get(k) is int i ? i : INT[k]; public static string Str(string k, string def = "") => Get(k) as string ?? def;
    static bool Has(string c) => Lang.All.Any(l => l.Code == c);
    public static List<string> Langs {
        get { var s = Str("langs").Split(',').Where(Has).ToList(); if (s.Count > 0) return s; return new[] { CultureInfo.InstalledUICulture.TwoLetterISOLanguageName, CultureInfo.CurrentUICulture.TwoLetterISOLanguageName, "en" }.Where(Has).Distinct().Take(3).ToList(); }
        set { Set("langs", string.Join(",", value)); }
    }
    public static string Active { get { var l = Langs; var a = Str("active"); return l.Contains(a) ? a : l[0]; } set { Set("active", value); } }
    public static bool Offline => Str("voice", "system") == "offline";
    public static bool Dark { get { string t = Str("theme", "system"); if (t == "dark") return true; if (t == "light") return false; try { using (var k = Registry.CurrentUser.OpenSubKey(@"Software\Microsoft\Windows\CurrentVersion\Themes\Personalize")) return k?.GetValue("AppsUseLightTheme") is int v && v == 0; } catch { return false; } } }
    public static List<KeyValuePair<string, string>> Shortcuts { get { try { return Json.Deserialize<List<Dictionary<string, string>>>(Str("shortcuts", "[]")).Select(o => new KeyValuePair<string, string>(o["k"], o["t"])).ToList(); } catch { return new List<KeyValuePair<string, string>>(); } } }
    const string RUN = @"Software\Microsoft\Windows\CurrentVersion\Run", NAME = "PakerKeyboard";
    public static bool Auto { get { try { using (var k = Registry.CurrentUser.OpenSubKey(RUN)) return k?.GetValue(NAME) != null; } catch { return false; } } set { try { using (var k = Registry.CurrentUser.CreateSubKey(RUN)) { if (value) k.SetValue(NAME, "\"" + System.Reflection.Assembly.GetEntryAssembly().Location + "\" /tlo"); else k.DeleteValue(NAME, false); } } catch { } } }
}
/// <summary>Napisy w 14 językach (teksty.json, klucz = polski tekst).</summary>
public static class Tx {
    static readonly string[] CODES = "pl en de fr es it pt nl cs sk uk ru tr zh".Split(' '); static Dictionary<string, object> t = new Dictionary<string, object>(); static int i = 1;
    public static string Code => CODES[i]; public static readonly Dictionary<string, string> Names = new Dictionary<string, string>();
    public static void Load() { try { t = Prefs.Json.Deserialize<Dictionary<string, object>>(File.ReadAllText(Path.Combine(Prefs.App, "dane", "teksty.json"))); } catch { } string l = Prefs.Str("lang"); if (Array.IndexOf(CODES, l) < 0) l = CultureInfo.CurrentUICulture.TwoLetterISOLanguageName; i = Array.IndexOf(CODES, l); if (i < 0) i = 1; }
    public static string T(string k) => t.TryGetValue(k, out var v) && v is IList l && i < l.Count ? l[i].ToString() : k;
}
}

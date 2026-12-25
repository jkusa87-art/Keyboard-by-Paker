using System; using System.Collections.Concurrent; using System.Collections.Generic; using System.IO; using System.Linq; using System.Threading; using PakerKeyboard.Core;
namespace PakerKeyboard {
/// <summary>Słowniki i nauczone słowa; cała praca idzie w jednym wątku w tle.</summary>
static class Store {
    static readonly BlockingCollection<Action> q = new BlockingCollection<Action>(); static readonly Dictionary<string, Pack> packs = new Dictionary<string, Pack>(); static string want = "";
    public static volatile Engine Engine; public static volatile Scam Scam; public static void Log(string s) { try { File.AppendAllText(Path.Combine(Prefs.Home, "dziennik.txt"), DateTime.Now.ToString("s") + " " + s + "\n"); } catch { } }
    static Store() { var t = new Thread(() => { foreach (var a in q.GetConsumingEnumerable()) try { a(); } catch (Exception e) { Log("błąd: " + e.GetType().Name + " " + e.StackTrace); } }) { IsBackground = true, Name = "slownik", Priority = ThreadPriority.AboveNormal }; t.Start(); }
    public static void Do(Action a) => q.Add(a);
    static string PathOf(string l) => Path.Combine(Prefs.Home, "nauczone-" + l + ".txt");
    static Pack Get(string l) { if (packs.TryGetValue(l, out var p)) return p; var lang = Lang.Of(l); Lexicon lx; using (var s = File.OpenRead(Path.Combine(Prefs.App, "dane", "dict", l + ".bin"))) using (var b = new BufferedStream(s, 1 << 20)) lx = Lexicon.Read(b); var own = new Personal(lang); try { if (File.Exists(PathOf(l))) own.Load(File.ReadAllText(PathOf(l))); } catch { } return packs[l] = new Pack(lang, lx, own); }
    public static void Open(string main, string second, Action done) { string k = main + "+" + second; if (k == want && Engine != null) { done(); return; } want = k; if (Engine?.Lang.Code != main) Engine = null; Do(() => { if (want != k) return; var e = new Engine(Get(main), second != null && second != main ? Get(second) : null); if (want == k) Engine = e; foreach (var x in packs.Keys.Where(x => x != main && x != second).ToList()) { SaveOne(x); packs.Remove(x); } if (Scam == null) Scam = new Scam(File.ReadAllText(Path.Combine(Prefs.App, "dane", "ochrona.tsv"))); GC.Collect(); done(); }); }
    static void SaveOne(string l) { if (packs.TryGetValue(l, out var p) && p.Own.Changed) { string f = PathOf(l); File.WriteAllText(f + ".tmp", p.Own.Save()); if (File.Exists(f)) File.Delete(f); File.Move(f + ".tmp", f); } }
    public static void Save() => Do(() => { foreach (var l in packs.Keys.ToList()) SaveOne(l); });
    /// <summary>Zmiana z okna ustawień.</summary>
    public static T Own<T>(string l, Func<Personal, T> f) { T r = default(T); var e = new ManualResetEventSlim(); Do(() => { try { r = f(Get(l).Own); SaveOne(l); } finally { e.Set(); } }); e.Wait(4000); return r; }
}
/// <summary>Historia schowka: tylko na tym komputerze, po godzinie znika, przypięte zostają.</summary>
sealed class Clips {
    public sealed class Item { public string t { get; set; } public long c { get; set; } public bool p { get; set; } }
    public List<Item> List = new List<Item>(); Item last; static string F => Path.Combine(Prefs.Home, "schowek.json"); static long Now => DateTimeOffset.UtcNow.ToUnixTimeMilliseconds();
    public Clips() { try { List = Prefs.Json.Deserialize<List<Item>>(File.ReadAllText(F)) ?? List; } catch { } Clean(); }
    public void Clean() { if (List.RemoveAll(i => !i.p && Now - i.c > 3600000) > 0) Save(); }
    public Item Fresh => last != null && Now - last.c < 120000 ? last : null;
    public void Add(string t, bool keep) { var i = List.FirstOrDefault(x => x.t == t) ?? new Item { t = t }; i.c = Now; last = i; if (!keep) return; List.Remove(i); List.Insert(0, i); while (List.Count(x => !x.p) > 30) List.Remove(List.Last(x => !x.p)); Clean(); Save(); }
    public void Remove(Item i) { List.Remove(i); if (last == i) last = null; Save(); } public void Pin(Item i) { i.p = !i.p; if (!i.p) i.c = Now; Save(); }
    void Save() { try { File.WriteAllText(F, Prefs.Json.Serialize(List)); } catch { } }
}
}

using System; using System.Collections.Generic; using System.Linq; using System.Text;
namespace PakerKeyboard.Core {
/// <summary>To, czego klawiatura nauczyła się od użytkownika. Zostaje na komputerze.</summary>
public sealed class Personal {
    readonly Lang lang; readonly Dictionary<string, int> words = new Dictionary<string, int>(), pairs = new Dictionary<string, int>(); readonly List<string> order = new List<string>(); readonly HashSet<string> hidden = new HashSet<string>(), keep = new HashSet<string>();
    public volatile Lexicon Lexicon = Lexicon.Empty; public bool Changed; public Personal(Lang l) { lang = l; }
    static string Lo(string s) => s.ToLowerInvariant();
    public bool IsHidden(string w) { lock (words) return hidden.Contains(Lo(w)); } public bool IsKept(string w) { lock (words) return keep.Contains(Lo(w)); }
    public bool Knows(string w) { lock (words) return words.TryGetValue(w, out int n) && n >= 2; } public int Pair(string p, string w) { lock (words) return pairs.TryGetValue(Lo(p) + "\t" + w, out int n) ? n : 0; }
    public List<string> After(string prev) { string p = Lo(prev) + "\t"; lock (words) return pairs.Where(e => e.Key.StartsWith(p, StringComparison.Ordinal) && e.Value >= 2).OrderByDescending(e => e.Value).Take(4).Select(e => e.Key.Substring(p.Length)).ToList(); }
    public List<string> List() { lock (words) return order.Where(w => words[w] >= 2).Reverse().ToList(); }
    void Set(string w, int n) { if (words.ContainsKey(w)) order.Remove(w); words[w] = n; order.Add(w); }
    public void Learn(string prev, string w, bool known) { lock (words) {
        if (w.Length < 2 || w.Length > 28 || hidden.Contains(Lo(w))) return; Changed = true; bool fresh = false;
        if (!known) { int n = (words.TryGetValue(w, out int o) ? o : 0) + 1; Set(w, n); fresh = n == 2; while (order.Count > 6000) { words.Remove(order[0]); order.RemoveAt(0); } }
        if (prev.Length > 0) { string k = Lo(prev) + "\t" + w; pairs[k] = (pairs.TryGetValue(k, out int o) ? o : 0) + 1; if (pairs.Count > 12000) foreach (var x in pairs.Where(e => e.Value == 1).Select(e => e.Key).Take(2000).ToList()) pairs.Remove(x); }
        if (fresh) Rebuild(); } }
    public void Add(string w) { lock (words) { Set(w, Math.Max(2, words.TryGetValue(w, out int n) ? n : 0)); hidden.Remove(Lo(w)); Changed = true; Rebuild(); } }
    public void KeepAsIs(string w) { lock (words) { keep.Add(Lo(w)); Changed = true; } }
    public void Forget(string w) { lock (words) { string l = Lo(w); foreach (var k in order.Where(x => Lo(x) == l).ToList()) { words.Remove(k); order.Remove(k); } foreach (var k in pairs.Keys.Where(k => { var s = k.Split('\t'); return s[0] == l || Lo(s[1]) == l; }).ToList()) pairs.Remove(k); hidden.Add(l); keep.Remove(l); Changed = true; Rebuild(); } }
    public void Clear() { lock (words) { words.Clear(); order.Clear(); pairs.Clear(); hidden.Clear(); keep.Clear(); Changed = true; Rebuild(); } }
    void Rebuild() => Lexicon = Lexicon.Build(words.Where(e => e.Value >= 2).Select(e => new KeyValuePair<string, double>(e.Key, -11.0 + Math.Log(Math.Min(200, e.Value)) * .8)).ToList(), lang);
    public string Save() { lock (words) { Changed = false; var b = new StringBuilder(); foreach (var w in order) b.Append("w\t" + w + "\t" + words[w] + "\n"); foreach (var p in pairs) b.Append("p\t" + p.Key + "\t" + p.Value + "\n"); foreach (var h in hidden) b.Append("h\t" + h + "\n"); foreach (var k in keep) b.Append("k\t" + k + "\n"); return b.ToString(); } }
    public void Load(string s) { lock (words) { foreach (var l in s.Split('\n')) { var f = l.Split('\t'); if (f[0] == "w" && f.Length == 3) Set(f[1], int.TryParse(f[2], out int n) ? n : 1); else if (f[0] == "p" && f.Length == 4) pairs[f[1] + "\t" + f[2]] = int.TryParse(f[3], out int m) ? m : 1; else if (f[0] == "h" && f.Length == 2) hidden.Add(f[1]); else if (f[0] == "k" && f.Length == 2) keep.Add(f[1]); } Changed = false; Rebuild(); } }
}
public sealed class Pack { public readonly Lang Lang; public readonly Lexicon Lex; public readonly Personal Own; public Pack(Lang l, Lexicon x, Personal o) { Lang = l; Lex = x; Own = o; } }

/// <summary>Łączy słowniki, kontekst i pamięć użytkownika. Odpowiednik core/Engine.kt.</summary>
public sealed class Engine {
    public enum Fix { Off, Soft, Normal }
    public sealed class Answer { public List<string> Words; public string FixTo; public bool Known; }
    public readonly Pack Main; readonly Pack second; readonly Decoder dec; public Lang Lang => Main.Lang; const float UNKNOWN = -17.5f;
    public Engine(Pack main, Pack second = null) { Main = main; this.second = second; dec = new Decoder(new Geo(main.Lang)); }
    IEnumerable<Pack> Packs { get { yield return Main; if (second != null) yield return second; } }
    static bool Same(string a, string b) => a.Equals(b, StringComparison.OrdinalIgnoreCase);
    static Lexicon.Next Ctx(Pack p, string prev) => prev.Length == 0 ? p.Lex.After(p.Lex.Size) : p.Lex.After(p.Lex.Find(prev, p.Lang));
    public bool Known(string w) => Packs.Any(p => p.Own.Knows(w) || p.Own.Knows(Lang.Lower(w)) || p.Lex.Find(w, p.Lang) >= 0);
    List<Cand> Merge(string prev, Func<Lexicon, Lexicon.Next, float, List<Cand>> get) {
        var m = new Dictionary<string, Cand>();
        foreach (var p in Packs) { float b = p == Main ? 0 : -1.6f; foreach (var l in new[] { get(p.Lex, Ctx(p, prev), b), get(p.Own.Lexicon, null, b) }) foreach (var c in l) { if (p.Own.IsHidden(c.Text)) continue; int n = p.Own.Pair(prev, c.Text); float s = c.Score + (n > 0 ? Math.Min(2.6f, .7f + .35f * n) : 0); if (!m.TryGetValue(c.Text, out var o) || o.Score < s) m[c.Text] = new Cand(c.Text, s, c.Cost, c.Whole); } }
        return m.Values.OrderByDescending(c => c.Score).ToList();
    }
    static int Style(string t) => t.Length == 0 || !char.IsUpper(t[0]) ? 0 : t.Length > 1 && t.All(c => !char.IsLetter(c) || char.IsUpper(c)) ? 2 : 1;
    public string Cased(string w, int style) => style == 1 ? Lang.Cap(w) : style == 2 ? Lang.Upper(w) : w;

    public Answer Suggest(IList<Tap> taps, string prev, bool start, Fix level) {
        string typed = new string(taps.Select(t => t.C).ToArray()), low = Lang.Lower(typed), at = start ? "" : prev; int st = Style(typed); bool known = Known(typed); var lx = Main.Lex;
        var list = Merge(at, (l, c, b) => dec.Type(l, taps, c, b));
        if (Lang.Code == "pl" && low.Length >= 3) foreach (var v in Sound(low)) { int i = lx.Find(v, Lang); if (i >= 0 && Same(lx.Text(i), v)) list.Add(new Cand(lx.Text(i), Decoder.LM * lx.Score(i, Ctx(Main, at)) - 2.6f, 2.6f, true)); }
        if (!known && low.Length >= 5) { var s = Split(low, at); if (s != null) list.Add(s); }
        list = list.OrderByDescending(c => c.Score).ToList(); var best = list.FirstOrDefault(c => c.Whole); string fix = null;
        bool skip = level == Fix.Off || best == null || typed.Any(c => !char.IsLetter(c) && c != '\'' && c != '-') || Packs.Any(p => p.Own.IsKept(typed)) || st == 1 && !start && !known && best.Cost > 1.5f && level == Fix.Soft || st == 2 || typed.Length < 2 && low != "i" && low != "z";
        if (!skip && !Same(best.Text, typed)) {
            bool same = best.Text.IndexOf(' ') < 0 && Lang.Key(best.Text) == Lang.Key(typed); var lit = list.FirstOrDefault(c => c.Whole && Same(c.Text, typed)); float margin = best.Score - (lit?.Score ?? Decoder.LM * UNKNOWN - .35f * Math.Min(4, typed.Length)); bool ok;
            if (known) ok = same && (level == Fix.Normal && lit != null && margin > 3.4f || Foreign(typed) && margin > 1f);
            else if (level == Fix.Soft) ok = same || best.Cost < 3.4f && typed.Length >= 4 && margin > 2.5f;
            else ok = same || margin > (typed.Length <= 3 ? 2.2f : .3f) && best.Cost < 1.8f + 1.35f * typed.Length;
            if (ok && !same) { var sec = list.Where(c => c.Whole && c != best && !Same(c.Text, typed)).Select(c => (float?)c.Score).Max(); if (sec != null && best.Score - sec < .1f) ok = false; }
            if (ok) fix = best.Text;
        }
        if (fix == null && level != Fix.Off && best != null && best.Text != typed && Same(best.Text, typed) && st == 0 && best.Text != low) fix = best.Text;
        var res = new List<string>(); if (fix != null) res.Add(Cased(fix, st)); foreach (var c in list) { if (res.Count >= 6) break; string t = Cased(c.Text, st); if (!res.Contains(t)) res.Add(t); }
        string f = fix == null ? null : Cased(fix, st); return new Answer { Words = res.Where(w => w != typed).Take(5).ToList(), FixTo = f == typed ? null : f, Known = known };
    }
    bool Foreign(string w) => Main.Lex.Find(w, Lang) < 0 && !Main.Own.Knows(w) && !Main.Own.Knows(Lang.Lower(w));
    int WordAt(string w) { var lx = Main.Lex; int e = lx.Find(w, Lang); if (e >= 0) return e; int n = lx.Node(Lang.Key(w)); return n <= 0 || lx.Word[n] == lx.Word[n + 1] ? -1 : lx.Word[n]; }
    Cand Split(string w, string at) {
        Cand best = null; var lx = Main.Lex; var c = Ctx(Main, at);
        for (int i = 1; i < w.Length - 1; i++) { if (i == 1 && "aiouwz".IndexOf(w[0]) < 0) continue; int a = WordAt(w.Substring(0, i)); if (a < 0 || lx.Lp(a) < -9) continue; int b = WordAt(w.Substring(i)); if (b < 0 || lx.Lp(b) < -12.5f) continue; float p = lx.After(a)?.Lp(b) ?? float.NaN; if (float.IsNaN(p)) continue; float s = Decoder.LM * (lx.Score(a, c) + p) - 2; if (best == null || s > best.Score) best = new Cand(lx.Text(a) + " " + lx.Text(b), s, 2, true); }
        return best;
    }
    public List<string> Glide(float[] x, float[] y, int n, string prev, bool start, int style) => Merge(start ? "" : prev, (l, c, b) => dec.Glide(l, x, y, n, c, b)).Select(c => Cased(c.Text, style)).Distinct().Take(5).ToList();
    public List<string> Next(string prev, bool start) {
        string p = start ? "" : prev; var res = new List<string>(); if (!start) { if (p.Length == 0) return res; res.AddRange(Main.Own.After(p)); }
        var c = Ctx(Main, p); if (c != null) foreach (int i in Enumerable.Range(0, c.Ids.Length).OrderByDescending(i => c.Lps[i]).Take(8)) { string t = Main.Lex.Text(c.Ids[i]); if (!res.Contains(t)) res.Add(t); }
        return res.Where(w => !Main.Own.IsHidden(w)).Select(w => start ? Lang.Cap(w) : w).Take(4).ToList();
    }
    public void Learn(string prev, bool start, string w) { string low = Lang.Lower(w), t = start && w.Length > 1 && w.Substring(1) == low.Substring(1) ? low : w; int i = Main.Lex.Find(t, Lang); Main.Own.Learn(start ? "" : prev, i >= 0 ? Main.Lex.Text(i) : t, Known(t)); }
    public void Forget(string w) { foreach (var p in Packs) p.Own.Forget(w); }
    static readonly string[] SOUND = "rz ż ż rz z rz ch h h ch u ó ó u om ą on ą en ę em ę ą om ę em sz rz sz ż".Split(' ');
    static IEnumerable<string> Sound(string w) { var o = new List<string>(); for (int q = 0; q < SOUND.Length; q += 2) { string a = SOUND[q], b = SOUND[q + 1]; for (int i = w.IndexOf(a, StringComparison.Ordinal); i >= 0; i = w.IndexOf(a, i + 1, StringComparison.Ordinal)) { string v = w.Substring(0, i) + b + w.Substring(i + a.Length); if (v != w && !o.Contains(v)) o.Add(v); } } return o; }
}
}

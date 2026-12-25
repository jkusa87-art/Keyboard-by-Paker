using System; using System.Collections.Generic; using System.Linq; using System.Text; using System.Text.RegularExpressions;
namespace PakerKeyboard.Core {
/// <summary>Ta sama ocena co wspolne/ochrona (oszustwa.js, adresy.js) i Scam.kt; dane z ochrona.tsv.</summary>
public sealed class Scam {
    sealed class Brand { public string W, Name; public string[] Ok; }
    readonly Dictionary<string, string> src = new Dictionary<string, string>(); readonly Dictionary<string, Regex> rx = new Dictionary<string, Regex>(); readonly List<Brand> brands = new List<Brand>();
    public Scam(string tsv) { foreach (var l in tsv.Split('\n')) { var f = l.TrimEnd('\r').Split('\t'); if (f[0] == "r") src[f[1]] = f[2]; else if (f[0] == "b") brands.Add(new Brand { W = f[1], Name = f[2], Ok = f[3].Split(' ') }); } }
    Regex R(string n) { if (!rx.TryGetValue(n, out var r)) rx[n] = r = new Regex(src[n], RegexOptions.CultureInvariant); return r; }
    static string Strip(string s, NormalizationForm f) => Regex.Replace(s.Normalize(f), "[\u0300-\u036f\u00ad\u200b-\u200f\u2060\ufeff]", "");
    static string Fold(string s) => Regex.Replace(Strip(s.ToLowerInvariant(), NormalizationForm.FormD).Replace('ł', 'l').Replace('ı', 'i').Replace("ß", "ss").Replace('’', '\'').Replace('`', '\''), "\\s+", " ");
    static readonly Regex HOST = new Regex("(?:https?://)?((?:[\\p{L}\\p{N}-]+\\.)+[\\p{L}]{2,24})(?::\\d+)?(?=[/?#\\s,;:!)\\]\"'<]|\\.?$|\\.\\s)", RegexOptions.IgnoreCase), TLD = new Regex("\\.(pl|com|net|org|eu|info|biz|top|xyz|site|online|shop|store|icu|cc|me|io|app|link|click|live|life|club|vip|ly|gl|gd|co|uk|de|fr|es|it|pt|nl|cz|sk|ua|ru|tr|cn|sbs|cfd|lol|bond|pro|space|website|fun|cyou|rest|buzz|cloud|page|dev|help|support|today|world)$");
    public static List<string> Hosts(string s) { var o = new List<string>(); foreach (Match m in HOST.Matches(s)) { string h = m.Groups[1].Value.ToLowerInvariant(); if (h.StartsWith("www.")) h = h.Substring(4); if (m.Value.StartsWith("http", StringComparison.OrdinalIgnoreCase) || TLD.IsMatch(h) && !(m.Index > 0 && s[m.Index - 1] == '@')) o.Add(h); } return o; }
    static bool In(string h, string d) => h == d || h.EndsWith("." + d, StringComparison.Ordinal);
    static readonly HashSet<string> SECOND = new HashSet<string>("com net org edu gov info biz co ac waw gda szczecin wroclaw krakow poznan lodz katowice lublin slask malopolska".Split(' ')), BADTLD = new HashSet<string>("tk ml ga cf gq cc ws to pw su ru cn".Split(' '));
    static string Base(string h) { var p = h.Split('.'); int n = p.Length; return string.Join(".", p.Skip(Math.Max(0, n - (n > 2 && p[n - 1].Length == 2 && SECOND.Contains(p[n - 2]) ? 3 : 2)))); }
    const string LOOK = "аaеeоoрpсcхxуyіiӏlοoαaıiłlóoąaęe0o1l3e5s@a";
    static string Flat(string s) { var b = new StringBuilder(); foreach (char c in Regex.Replace(s.Normalize(NormalizationForm.FormKD), "[\u0300-\u036f]", "")) { int i = -1; for (int k = 0; k < LOOK.Length; k += 2) if (LOOK[k] == c) { i = k; break; } b.Append(i < 0 ? c : LOOK[i + 1]); } return b.ToString().Replace("rn", "m").Replace("vv", "w"); }
    static bool Official(string h, Brand b) { if (b.Ok.Any(d => In(h, d))) return true; string d0 = Base(h); int i = d0.IndexOf('.'); if (i < 0) return false; string t = d0.Substring(i + 1); return d0.Substring(0, i) == b.W && Regex.IsMatch(t, "^([a-z]{2}|com|eu)$") && !BADTLD.Contains(t); }
    public bool Trusted(string h) => brands.Any(b => Official(h, b));
    public string Fake(string h) {
        h = h.TrimEnd('.'); if (In(h, "gov.pl") || Trusted(h)) return null; string label = Base(h).Split('.')[0];
        foreach (var b in brands) { if (b.Ok.Any(d => d.IndexOf('.') >= 0 && Regex.IsMatch(h, "(^|[.-])" + d.Replace(".", "[.-]") + "[.-]")) && !Regex.IsMatch(h, "(^|\\.)(web\\.archive\\.org|translate\\.goog)$")) return b.Name; if (label != b.W && label.Length >= b.W.Length && Flat(label) == b.W) return b.Name; } return null;
    }
    public string Check(string text) {
        string s = text.Length > 12000 ? text.Substring(0, 12000) : text; if (Hosts(s).Any(h => Fake(h) != null)) return "link"; int lv; if (s.Length <= 700) return One(s, out lv); string best = null; int bl = 0;
        for (int i = 0; i < s.Length; i += 350) { var r = One(s.Substring(i, Math.Min(500, s.Length - i)), out lv); if (r != null && lv > bl) { best = r; bl = lv; } if (bl == 2) break; } return best;
    }
    string One(string raw, out int lv) {
        lv = 2; if (raw.Trim().Length < 6) return null; string t = Fold(raw); bool H(string n) => R(n).IsMatch(t); bool link = Hosts(raw).Any(h => !Trusted(h));
        if (H("SAFE") && (H("POLICE") || H("MONEY"))) return "safe"; if (H("RAPP") && H("INSTALL") && H("WHYAPP")) return "remote"; if (H("PAYBTC") && H("EXTORT") && H("SHAME")) return "extort"; if (H("SEED") && (H("ASKC") || H("VERIFY") || link)) return "seed";
        if (H("NEWNUM") && (H("MONEY") || H("URGENT") || H("RELATIVE") || H("WRITE"))) { lv = H("RELATIVE") || H("MONEY") ? 2 : 1; return "family"; }
        if (H("BLIK") && (H("LEND") || H("ASKC"))) return "blik"; if (H("N_CODE") && !H("NOSHARE")) return "code";
        if (link) { if (H("PARCEL") && (H("FEE") || H("HOLD"))) return "parcel"; if (H("TAX") || H("BILL")) { lv = 1; return "fine"; } if (H("N_ACC") && H("VERIFY")) return "account"; if (H("PRIZE")) return "prize"; if (H("VOTE")) { lv = 1; return "vote"; } }
        if (H("RECEIVE") && (link || H("CARD")) || H("SHOPPAY") && link) return "shop"; if (H("JOB") || H("DAILY") && H("WRITE")) return "job"; if (H("INVEST") && (H("GAIN") || H("DAILY"))) return "invest"; if (H("MONEY") && H("URGENT")) { lv = 1; return "money"; } return null;
    }
    /// <summary>Użytkownik sam właśnie wpisał kod BLIK albo numer karty.</summary>
    public static string Leaking(string b) {
        if (Regex.IsMatch(b, "(?<!\\d)\\d{3}[ -]?\\d{3}$") && Regex.IsMatch(b, "blik", RegexOptions.IgnoreCase)) return "blik"; var m = Regex.Match(b, "(?<!\\d)(?:\\d[ -]?){15}\\d$"); if (!m.Success) return null;
        var d = m.Value.Where(char.IsDigit).Reverse().ToArray(); int s = 0; for (int i = 0; i < d.Length; i++) { int v = d[i] - '0'; if (i % 2 == 1) { v *= 2; if (v > 9) v -= 9; } s += v; } return s % 10 == 0 && "23456".IndexOf(d[d.Length - 1]) >= 0 ? "card" : null;
    }
}
}

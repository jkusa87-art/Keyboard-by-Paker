using System; using System.Collections.Generic; using System.Globalization; using System.Linq; using System.Text;
namespace PakerKeyboard.Core {
/// <summary>Język pisania: układ liter i znaki pod przytrzymaniem. Odpowiednik core/Lang.kt z wersji na Androida.</summary>
public sealed class Lang {
    public readonly string Code, Name; public readonly string[] Rows; public readonly CultureInfo Culture; public readonly bool Latin; public readonly int Cols;
    public readonly Dictionary<char, string> Alts = new Dictionary<char, string>(); readonly Dictionary<char, char> folds = new Dictionary<char, char>();
    const string COMMON = "aàáâäæãåāą cçćč eèéêëēęě iîïíīįìı lł nñńň oôöòóœøōõő sßśšş uûüùúūůű yÿý zžźż dď tť rř gğ";
    Lang(string code, string name, string own, params string[] rows) {
        Code = code; Name = name; Rows = rows; Culture = new CultureInfo(code); Latin = rows[0][0] < 'ɏ'; Cols = Math.Max(10, rows.Max(r => r.Length)); var order = new List<char>();
        void Put(char k, string v) { if (!Alts.ContainsKey(k)) order.Add(k); Alts[k] = v; }
        foreach (var p in own.Split(' ')) if (p.Length > 1) Put(p[0], p.Substring(1));
        if (Latin) foreach (var p in COMMON.Split(' ')) { char k = p[0]; string has = Alts.TryGetValue(k, out var h) ? h : ""; Put(k, has + new string(p.Skip(1).Where(c => has.IndexOf(c) < 0 && !rows.Any(r => r.IndexOf(c) >= 0)).ToArray())); }
        foreach (var k in order) if (rows.Any(r => r.IndexOf(k) >= 0)) foreach (char c in Alts[k]) if (!folds.ContainsKey(c)) folds[c] = k;
        foreach (var r in rows) foreach (char c in r) folds[c] = c;
    }
    char Low(char c) => Code == "tr" ? (c == 'I' ? 'ı' : c == 'İ' ? 'i' : char.ToLowerInvariant(c)) : char.ToLowerInvariant(c);
    /// <summary>Klawisz, na którym leży znak; '\0', gdy znak nie ma klawisza (np. apostrof).</summary>
    public char Fold(char ch) {
        char c = Low(ch); lock (folds) { if (folds.TryGetValue(c, out var f)) return f; if (!char.IsLetter(c)) return '\0'; char b = c.ToString().Normalize(NormalizationForm.FormD)[0]; var r = folds.TryGetValue(b, out var g) ? g : '\0'; folds[c] = r; return r; }
    }
    public string Lower(string s) => s.ToLower(Culture); public string Upper(string s) => s.ToUpper(Culture);
    public string Cap(string s) => s.Length == 0 ? s : Upper(s.Substring(0, 1)) + s.Substring(1);
    public string Key(string w) { var b = new StringBuilder(); foreach (char c in w) { char k = Fold(c); if (k != '\0') b.Append(k); } return b.ToString(); }
    public static readonly Lang[] All = {
        new Lang("pl", "Polski", "aą cć eę lł nń oó sś zżź", "qwertyuiop", "asdfghjkl", "zxcvbnm"),
        new Lang("en", "English", "", "qwertyuiop", "asdfghjkl", "zxcvbnm"),
        new Lang("de", "Deutsch", "sß", "qwertzuiopü", "asdfghjklöä", "yxcvbnm"),
        new Lang("fr", "Français", "eéèêë aàâæ uùûü iîï oôœ cç yÿ", "azertyuiop", "qsdfghjklm", "wxcvbn"),
        new Lang("es", "Español", "aá eé ií oó uúü", "qwertyuiop", "asdfghjklñ", "zxcvbnm"),
        new Lang("it", "Italiano", "aà eèé iì oò uù", "qwertyuiop", "asdfghjkl", "zxcvbnm"),
        new Lang("pt", "Português", "aãáâà eéê ií oõóô uú", "qwertyuiop", "asdfghjklç", "zxcvbnm"),
        new Lang("nl", "Nederlands", "eéëè iïí oöó uü", "qwertyuiop", "asdfghjkl", "zxcvbnm"),
        new Lang("cs", "Čeština", "aá cč dď eěé ií nň oó rř sš tť uůú yý zž", "qwertzuiop", "asdfghjkl", "yxcvbnm"),
        new Lang("sk", "Slovenčina", "aáä cč dď eé ií lľĺ nň oôó rŕ sš tť uú yý zž", "qwertzuiop", "asdfghjkl", "yxcvbnm"),
        new Lang("uk", "Українська", "гґ", "йцукенгшщзхї", "фівапролджє", "ячсмитьбю"),
        new Lang("ru", "Русский", "её", "йцукенгшщзхъ", "фывапролджэ", "ячсмитьбю"),
        new Lang("tr", "Türkçe", "aâ", "qwertyuıopğü", "asdfghjklşi", "zxcvbnmöç"),
    };
    public static Lang Of(string code) => All.FirstOrDefault(l => l.Code == code) ?? All[1];
}
/// <summary>Położenie liter w jednostkach klawisza: środek pierwszego klawisza to (0,5; 0,5).</summary>
public sealed class Geo {
    public readonly Lang Lang; readonly Dictionary<char, float> x = new Dictionary<char, float>(), y = new Dictionary<char, float>();
    public Geo(Lang l) { Lang = l; for (int r = 0; r < l.Rows.Length; r++) { string s = l.Rows[r]; float off = (l.Cols - s.Length) / 2f; for (int i = 0; i < s.Length; i++) { x[s[i]] = off + i + .5f; y[s[i]] = r + .5f; } } }
    char K(char c) => x.ContainsKey(c) ? c : Lang.Fold(c);
    public float X(char c) => x.TryGetValue(K(c), out var v) ? v : -9f; public float Y(char c) => y.TryGetValue(K(c), out var v) ? v : -9f;
}
}

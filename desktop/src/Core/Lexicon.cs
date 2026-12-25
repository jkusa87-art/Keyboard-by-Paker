using System; using System.Collections.Generic; using System.IO; using System.Linq; using System.Text;
namespace PakerKeyboard.Core {
/// <summary>Słownik: ten sam plik i ta sama budowa co core/Lexicon.kt.</summary>
public sealed class Lexicon {
    public char[] Ch; public int[] Child, Word; public byte[] Max, Freq; int[] off, pOff, pNext; byte[] blob, pW;
    public int Size => Freq.Length;
    public string Text(int i) => Encoding.UTF8.GetString(blob, off[i], off[i + 1] - off[i]);
    public static float LpOf(byte b) => (b - 255) / 12f; public float Lp(int i) => LpOf(Freq[i]);
    static byte ByteOf(double lp) => (byte)Math.Max(0, Math.Min(255, (int)(255 + lp * 12)));
    public int Step(int node, char c) { for (int k = Child[node]; k < Child[node + 1]; k++) if (Ch[k] == c) return k; return -1; }
    public int Node(string key) { int n = 0; foreach (char c in key) { n = Step(n, c); if (n < 0) return -1; } return n; }
    public int Find(string w, Lang lang) {
        int n = Node(lang.Key(w)); if (n <= 0) return -1; int alt = -1;
        for (int i = Word[n]; i < Word[n + 1]; i++) { string t = Text(i); if (t == w) return i; if (alt < 0 && t.Equals(w, StringComparison.OrdinalIgnoreCase)) alt = i; } return alt;
    }
    public sealed class Next { public int[] Ids; public float[] Lps; public float Lp(int i) { int k = Array.BinarySearch(Ids, i); return k < 0 ? float.NaN : Lps[k]; } }
    public Next After(int prev) {
        if (prev < 0 || pOff.Length < 2 || prev >= pOff.Length - 1) return null; int a = pOff[prev], b = pOff[prev + 1]; if (a == b) return null;
        var n = new Next { Ids = new int[b - a], Lps = new float[b - a] }; Array.Copy(pNext, a, n.Ids, 0, b - a); for (int i = 0; i < b - a; i++) n.Lps[i] = LpOf(pW[a + i]); return n;
    }
    public float Score(int i, Next ctx) { float u = Lp(i); if (ctx == null) return u; float b = ctx.Lp(i); return float.IsNaN(b) ? u - 1.05f : (float)Math.Log(.35 * Math.Exp(u) + .65 * Math.Exp(b)); }

    public static Lexicon Read(Stream s) {
        var r = new BinaryReader(s); int I() { var b = r.ReadBytes(4); return b[0] << 24 | b[1] << 16 | b[2] << 8 | b[3]; }
        if (I() != 0x504B4C31) throw new InvalidDataException("słownik"); int n = I(), w = I(), bl = I(), pn = I(); byte[] B(int k) => r.ReadBytes(k);
        int[] Acc(byte[] c, int from) { var a = new int[c.Length + 1]; a[0] = from; for (int i = 0; i < c.Length; i++) a[i + 1] = a[i] + c[i]; return a; }
        var x = new Lexicon(); byte[] hi = B(n), lo = B(n); x.Ch = new char[n]; for (int i = 0; i < n; i++) x.Ch[i] = (char)(hi[i] << 8 | lo[i]);
        x.Child = Acc(B(n), 1); x.Word = Acc(B(n), 0); x.Max = B(n); x.off = Acc(B(w), 0); x.Freq = B(w); x.blob = B(bl); x.pOff = Acc(B(w + 1), 0);
        byte[] p2 = B(pn), p1 = B(pn), p0 = B(pn); x.pNext = new int[pn]; for (int i = 0; i < pn; i++) x.pNext[i] = p2[i] << 16 | p1[i] << 8 | p0[i]; x.pW = B(pn); return x;
    }
    public static readonly Lexicon Empty = Build(new List<KeyValuePair<string, double>>(), Lang.Of("en"));
    /// <summary>Mały słownik z nauczonych słów.</summary>
    public static Lexicon Build(List<KeyValuePair<string, double>> words, Lang lang) {
        var e = words.Select(p => new { k = lang.Key(p.Key), w = p.Key, f = ByteOf(p.Value) }).Where(p => p.k.Length > 0 && Encoding.UTF8.GetByteCount(p.w) < 256).OrderBy(p => p.k, StringComparer.Ordinal).ThenByDescending(p => p.f).ToList();
        var ch = new StringBuilder("\0"); var child = new List<int> { 1 }; var word = new List<int> { 0 }; var ord = new List<int>(); var lo = new List<int> { 0 }; var hi = new List<int> { e.Count }; int depth = 0;
        while (lo.Count > 0) {
            var nl = new List<int>(); var nh = new List<int>();
            for (int q = 0; q < lo.Count; q++) { int i = lo[q], end = hi[q]; while (i < end && e[i].k.Length == depth) ord.Add(i++); word.Add(ord.Count); while (i < end) { char c = e[i].k[depth]; int j = i; while (j < end && e[j].k[depth] == c) j++; ch.Append(c); nl.Add(i); nh.Add(j); i = j; } child.Add(ch.Length); }
            lo = nl; hi = nh; depth++;
        }
        var x = new Lexicon { Ch = ch.ToString().ToCharArray(), Child = child.ToArray(), Word = word.ToArray(), Freq = ord.Select(i => e[i].f).ToArray() }; int n = x.Ch.Length; x.Max = new byte[n];
        for (int i = n - 1; i >= 0; i--) { byte m = 0; for (int w = x.Word[i]; w < x.Word[i + 1]; w++) m = Math.Max(m, x.Freq[w]); for (int k = x.Child[i]; k < x.Child[i + 1]; k++) m = Math.Max(m, x.Max[k]); x.Max[i] = m; }
        var ms = new MemoryStream(); x.off = new int[ord.Count + 1]; for (int i = 0; i < ord.Count; i++) { var b = Encoding.UTF8.GetBytes(e[ord[i]].w); ms.Write(b, 0, b.Length); x.off[i + 1] = (int)ms.Length; }
        x.blob = ms.ToArray(); x.pOff = new int[0]; x.pNext = new int[0]; x.pW = new byte[0]; return x;
    }
}
}

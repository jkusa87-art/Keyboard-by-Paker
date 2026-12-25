using System; using System.Collections.Generic; using System.Linq;
namespace PakerKeyboard.Core {
/// <summary>Dotknięcie klawisza w jednostkach klawisza; Exact = znak wybrany z listy po przytrzymaniu.</summary>
public struct Tap { public float X, Y; public char C; public bool Exact; public Tap(float x, float y, char c, bool exact = false) { X = x; Y = y; C = c; Exact = exact; } }
public sealed class Cand { public string Text; public float Score, Cost; public bool Whole; public Cand(string t, float s, float c, bool w) { Text = t; Score = s; Cost = c; Whole = w; } }

/// <summary>Zgaduje słowa z dotknięć i z przesunięcia palca. Odpowiednik core/Decoder.kt, te same liczby.</summary>
public sealed class Decoder {
    public const float LM = .75f, STEP = .22f; const int BEAM = 160, GBEAM = 500; const float SIG = .46f, OMIT = 4.6f, EXTRA = 4.6f, SWAP = 3.6f, FAR = 6.5f, GP = 2.2f, GD = 1.5f, GL = 1f, GCAP = 8f, GN = -.7f, GY = 1.6f, GS = 6.2f;
    readonly Geo geo; public Decoder(Geo g) { geo = g; }

    sealed class Beam {
        public readonly List<int> Node = new List<int>(); public readonly List<float> Cost = new List<float>(); public readonly List<int> Ed = new List<int>(); readonly Dictionary<int, int> at = new Dictionary<int, int>();
        public void Add(int nd, float c, int e) { if (at.TryGetValue(nd, out int i)) { if (c < Cost[i]) { Cost[i] = c; Ed[i] = e; } return; } at[nd] = Node.Count; Node.Add(nd); Cost.Add(c); Ed.Add(e); }
        public float Limit(Lexicon lx, int k) { if (Node.Count <= k) return float.MaxValue; var s = new float[Node.Count]; for (int i = 0; i < s.Length; i++) s[i] = Cost[i] - LM * Lexicon.LpOf(lx.Max[Node[i]]) * .5f; Array.Sort(s); return s[k]; }
    }

    public List<Cand> Type(Lexicon lx, IList<Tap> taps, Lexicon.Next ctx, float bias = 0, int limit = 8) {
        int n = taps.Count; if (n == 0 || n > 28 || lx.Size == 0) return new List<Cand>(); var L = geo.Lang;
        var keys = taps.Select(t => L.Fold(t.C)).ToArray(); int maxEd = n <= 2 ? 0 : n <= 4 ? 1 : 2; var memo = new Dictionary<char, float>[n]; for (int i = 0; i < n; i++) memo[i] = new Dictionary<char, float>();
        float Sub(int i, char c) {
            if (memo[i].TryGetValue(c, out float v)) return v; float dx = geo.X(c) - taps[i].X, dy = geo.Y(c) - taps[i].Y, s = (dx * dx + dy * dy) / (2 * SIG * SIG);
            v = taps[i].Exact && c != keys[i] ? FAR + 3 : Math.Min(s, FAR) + (i == 0 && c != keys[i] ? .7f : 0f); memo[i][c] = v; return v;
        }
        var b = new Beam[n + 1]; for (int i = 0; i <= n; i++) b[i] = new Beam(); b[0].Add(0, 0, 0);
        for (int i = 0; i <= n; i++) {
            var q = b[i]; float lim = q.Limit(lx, BEAM);
            for (int k = 0; k < q.Node.Count; k++) {
                int nd = q.Node[k], e = q.Ed[k]; float co = q.Cost[k]; if (co - LM * Lexicon.LpOf(lx.Max[nd]) * .5f > lim) continue; int a = lx.Child[nd], z = lx.Child[nd + 1];
                if (i < n) for (int c = a; c < z; c++) { float s = Sub(i, lx.Ch[c]); if (s < FAR || e < maxEd) b[i + 1].Add(c, co + s, s < FAR - .01f ? e : e + 1); }
                if (e < maxEd) {
                    if (i > 0) for (int c = a; c < z; c++) q.Add(c, co + (lx.Ch[c] == lx.Ch[nd] ? OMIT * .55f : OMIT), e + 1);
                    if (i >= 1 && i < n) b[i + 1].Add(nd, co + (keys[i] == keys[i - 1] ? EXTRA * .5f : EXTRA), e + 1);
                    if (i + 1 < n) { int c1 = lx.Step(nd, keys[i + 1]); if (c1 > 0) { int c2 = lx.Step(c1, keys[i]); if (c2 > 0 && keys[i] != keys[i + 1]) b[i + 2].Add(c2, co + SWAP, e + 1); } }
                }
            }
        }
        var res = new Dictionary<string, Cand>(); var end = b[n]; string typed = new string(taps.Select(t => t.C).ToArray()); var marks = taps.Where(t => t.Exact || L.Fold(t.C) != char.ToLowerInvariant(t.C)).Select(t => char.ToLowerInvariant(t.C)).ToList();
        void Put(int w, float cost, bool whole, float extra) {
            string t = lx.Text(w); float c = cost; foreach (char m in marks) if (t.IndexOf(m.ToString(), StringComparison.OrdinalIgnoreCase) < 0) c += 3.5f; if (marks.Count == 0 && whole && t.Equals(typed, StringComparison.OrdinalIgnoreCase)) c -= .35f;
            float s = LM * lx.Score(w, ctx) - c - extra + bias; if (!res.TryGetValue(t, out var o) || o.Score < s) res[t] = new Cand(t, s, c, whole);
        }
        var idx = Enumerable.Range(0, end.Node.Count).OrderBy(i => end.Cost[i] - LM * Lexicon.LpOf(lx.Max[end.Node[i]]) * .7f).Take(60).ToList();
        foreach (int i in idx) { int nd = end.Node[i]; for (int w = lx.Word[nd]; w < lx.Word[nd + 1]; w++) Put(w, end.Cost[i], true, 0); }
        if (n >= 2 || limit > 3) foreach (int i in idx.Take(6)) { // dokończenia
            var pq = new Heap(); int nd0 = end.Node[i], tries = 0, got = 0; for (int c = lx.Child[nd0]; c < lx.Child[nd0 + 1]; c++) pq.Add(c, 1, Lexicon.LpOf(lx.Max[c]));
            while (pq.Count > 0 && tries++ < 120 && got < 12) { pq.Pop(out int nd, out int dep); for (int w = lx.Word[nd]; w < lx.Word[nd + 1]; w++) { Put(w, end.Cost[i], false, 1.1f + .22f * dep + (n < 3 ? 1f : 0f)); got++; } if (dep < 14) for (int c = lx.Child[nd]; c < lx.Child[nd + 1]; c++) pq.Add(c, dep + 1, Lexicon.LpOf(lx.Max[c]) - .05f * dep); }
        }
        return res.Values.OrderByDescending(c => c.Score).Take(limit).ToList();
    }
    sealed class Heap { // kolejka: największe pierwsze
        readonly List<(float s, int nd, int dep)> h = new List<(float, int, int)>(); public int Count => h.Count;
        public void Add(int nd, int dep, float s) { h.Add((s, nd, dep)); int i = h.Count - 1; while (i > 0 && h[(i - 1) / 2].s < h[i].s) { var t = h[i]; h[i] = h[(i - 1) / 2]; h[(i - 1) / 2] = t; i = (i - 1) / 2; } }
        public void Pop(out int nd, out int dep) { (_, nd, dep) = h[0]; h[0] = h[h.Count - 1]; h.RemoveAt(h.Count - 1); int i = 0; while (true) { int l = 2 * i + 1; if (l >= h.Count) break; if (l + 1 < h.Count && h[l + 1].s > h[l].s) l++; if (h[l].s <= h[i].s) break; var t = h[i]; h[i] = h[l]; h[l] = t; i = l; } }
    }

    static void Resample(float[] px, float[] py, int n, out float[] ox, out float[] oy) {
        var x = new List<float>(); var y = new List<float>(); ox = oy = new float[0]; if (n == 0) return; x.Add(px[0]); y.Add(py[0]); float cx = px[0], cy = py[0];
        for (int i = 1; i < n; i++) while (true) { float dx = px[i] - cx, dy = py[i] - cy, d = (float)Math.Sqrt(dx * dx + dy * dy); if (d < STEP) break; cx += dx / d * STEP; cy += dy / d * STEP; x.Add(cx); y.Add(cy); }
        x.Add(px[n - 1]); y.Add(py[n - 1]); if (x.Count > 260) { int s = x.Count / 260 + 1; ox = Enumerable.Range(0, x.Count / s).Select(i => x[i * s]).ToArray(); oy = Enumerable.Range(0, y.Count / s).Select(i => y[i * s]).ToArray(); return; }
        ox = x.ToArray(); oy = y.ToArray();
    }

    public List<Cand> Glide(Lexicon lx, float[] gx, float[] gy, int len, Lexicon.Next ctx, float bias = 0, int limit = 6) {
        var none = new List<Cand>(); if (lx.Size == 0) return none; Resample(gx, gy, len, out var x, out var y); int m = x.Length; if (m < 3) return none; const float INF = 1e6f;
        var near = new Dictionary<char, float[]>(); float[] Pt(char c) { if (near.TryGetValue(c, out var a)) return a; float cx = geo.X(c), cy = geo.Y(c); a = new float[m]; for (int i = 0; i < m; i++) { float dx = x[i] - cx, dy = (y[i] - cy) * GY; a[i] = Math.Min(GCAP, GP * (dx * dx + dy * dy)); } return near[c] = a; }
        var segs = new Dictionary<int, float[]>(); float[] Seg(char a, char b) {
            int key = a * 65536 + b; if (segs.TryGetValue(key, out var r)) return r; float ax = geo.X(a), ay = geo.Y(a), bx = geo.X(b) - ax, by = geo.Y(b) - ay, l2 = Math.Max(1e-6f, bx * bx + by * by), s = 0; r = new float[m];
            for (int i = 0; i < m; i++) { float u = Math.Max(0, Math.Min(1, ((x[i] - ax) * bx + (y[i] - ay) * by) / l2)), dx = x[i] - ax - u * bx, dy = (y[i] - ay - u * by) * GY; s += Math.Min(GS, dx * dx + dy * dy) * STEP * GD; r[i] = s; } return segs[key] = r;
        }
        var nodes = new List<int>(); var cols = new List<float[]>(); var res = new Dictionary<string, Cand>();
        for (int c = lx.Child[0]; c < lx.Child[1]; c++) { float p = Pt(lx.Ch[c])[0]; if (p < GCAP) { nodes.Add(c); var a = new float[m]; for (int i = 1; i < m; i++) a[i] = INF; a[0] = p; cols.Add(a); } }
        for (int dep = 1; nodes.Count > 0 && dep < 24; dep++) {
            var nn = new List<int>(); var nc = new List<float[]>(); var ns = new List<float>();
            for (int q = 0; q < nodes.Count; q++) {
                int nd = nodes[q]; var col = cols[q]; float co = col[m - 1];
                if (co <= 60) for (int w = lx.Word[nd]; w < lx.Word[nd + 1]; w++) { float s = GL * lx.Score(w, ctx) - co - GN * dep + bias; string t = lx.Text(w); if (!res.TryGetValue(t, out var o) || o.Score < s) res[t] = new Cand(t, s, co, true); }
                char a = lx.Ch[nd];
                for (int c = lx.Child[nd]; c < lx.Child[nd + 1]; c++) {
                    char b = lx.Ch[c]; float lm = GL * Lexicon.LpOf(lx.Max[c]); if (b == a) { nn.Add(c); nc.Add(col); ns.Add(col.Min() - lm); continue; }
                    var p = Pt(b); var sg = Seg(a, b); var r = new float[m]; float run = INF, best = INF;
                    for (int j = 0; j < m; j++) { float v = col[j] - sg[j]; r[j] = run < INF / 2 ? Math.Min(INF, run + sg[j] + p[j]) : INF; if (v < run) run = v; if (r[j] < best && p[j] < GCAP) best = r[j]; }
                    if (best < 40) { nn.Add(c); nc.Add(r); ns.Add(best - lm); }
                }
            }
            if (nn.Count > GBEAM) { var o = Enumerable.Range(0, nn.Count).OrderBy(i => ns[i]).Take(GBEAM).ToList(); nodes = o.Select(i => nn[i]).ToList(); cols = o.Select(i => nc[i]).ToList(); } else { nodes = nn; cols = nc; }
        }
        return res.Values.OrderByDescending(c => c.Score).Take(limit).ToList();
    }
}
}

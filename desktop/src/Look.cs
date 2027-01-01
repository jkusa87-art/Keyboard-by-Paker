using System; using System.Collections.Generic; using System.Drawing; using System.Drawing.Drawing2D; using System.Globalization;
namespace PakerKeyboard {
/// <summary>Kolory i ikony: te same co na Androidzie.</summary>
sealed class Look {
    public readonly Color Bg, Key, Fn, Down, Ink, Soft, Acc, AccText, OnAcc, Line, Warn, WarnBg; public readonly bool Dark;
    static Color C(string h) => ColorTranslator.FromHtml(h);
    public Look(bool dark) { Dark = dark; Color P(string l, string d) => C(dark ? d : l); Bg = P("#E1E6EE", "#0B101B"); Key = P("#FFFFFF", "#1F283A"); Fn = P("#CBD3E0", "#141B2A"); Down = P("#FFD9B8", "#4A3426"); Ink = P("#101828", "#F3F6FB"); Soft = P("#4B5870", "#B3BFD3"); Acc = P("#F97316", "#F97316"); AccText = P("#9A3412", "#FDBA74"); OnAcc = P("#101828", "#101828"); Line = P("#C3CBD9", "#263147"); Warn = P("#B3263B", "#FF7384"); WarnBg = P("#FBE3E6", "#3A1A22"); }
    public static GraphicsPath Round(RectangleF r, float d) { var p = new GraphicsPath(); d = Math.Min(d, Math.Min(r.Width, r.Height)); if (d <= 0) { p.AddRectangle(r); return p; } p.AddArc(r.X, r.Y, d, d, 180, 90); p.AddArc(r.Right - d, r.Y, d, d, 270, 90); p.AddArc(r.Right - d, r.Bottom - d, d, d, 0, 90); p.AddArc(r.X, r.Bottom - d, d, d, 90, 90); p.CloseFigure(); return p; }
    public static void Fill(Graphics g, RectangleF r, float d, Color c) { using (var p = Round(r, d)) using (var b = new SolidBrush(c)) g.FillPath(b, p); }

    /// <summary>Rysuje ikonę zapisaną jak w SVG (M, L, H, V, A tylko jako półkola pominięte na łuki, C, Z) w polu 24×24.</summary>
    public static void Icon(Graphics g, string name, RectangleF box, Color c) {
        if (!Icons.D.TryGetValue(name, out var d)) return; bool fill = d[0] == '!'; if (fill) d = d.Substring(1); float s = Math.Min(box.Width, box.Height) / 24f, ox = box.X + (box.Width - 24 * s) / 2, oy = box.Y + (box.Height - 24 * s) / 2;
        using (var path = new GraphicsPath(FillMode.Winding)) {
            var t = d.Split(new[] { ' ' }, StringSplitOptions.RemoveEmptyEntries); float x = 0, y = 0, sx = 0, sy = 0; char op = 'M'; int i = 0; float N() => float.Parse(t[i++], CultureInfo.InvariantCulture); PointF P(float a, float b) => new PointF(ox + a * s, oy + b * s);
            while (i < t.Length) {
                if (char.IsLetter(t[i][0])) { op = t[i][0]; if (t[i].Length > 1) t[i] = t[i].Substring(1); else i++; if (op == 'Z') { path.CloseFigure(); x = sx; y = sy; continue; } }
                float nx = x, ny = y; switch (op) {
                    case 'M': x = sx = N(); y = sy = N(); path.StartFigure(); op = 'L'; continue; case 'L': nx = N(); ny = N(); break; case 'H': nx = N(); break; case 'V': ny = N(); break;
                    case 'C': { float a = N(), b = N(), e = N(), f = N(); nx = N(); ny = N(); path.AddBezier(P(x, y), P(a, b), P(e, f), P(nx, ny)); x = nx; y = ny; continue; }
                    case 'A': { float rx = N(); N(); N(); bool large = N() == 1, sweep = N() == 1; nx = N(); ny = N(); Arc(path, P, x, y, nx, ny, rx, large, sweep, s); x = nx; y = ny; continue; }
                }
                path.AddLine(P(x, y), P(nx, ny)); x = nx; y = ny;
            }
            using (var pen = new Pen(c, 1.9f * s) { StartCap = LineCap.Round, EndCap = LineCap.Round, LineJoin = LineJoin.Round }) { if (fill) using (var b = new SolidBrush(c)) g.FillPath(b, path); g.DrawPath(pen, path); }
        }
    }
    static void Arc(GraphicsPath p, Func<float, float, PointF> P, float x1, float y1, float x2, float y2, float r, bool large, bool sweep, float s) {
        float dx = x2 - x1, dy = y2 - y1, q = (float)Math.Sqrt(dx * dx + dy * dy); r = Math.Max(r, q / 2); float h = (float)Math.Sqrt(Math.Max(0, r * r - q * q / 4)), mx = (x1 + x2) / 2, my = (y1 + y2) / 2, sg = large != sweep ? 1 : -1, cx = mx - sg * h * dy / q * 1, cy = my + sg * h * dx / q;
        double a1 = Math.Atan2(y1 - cy, x1 - cx) * 180 / Math.PI, a2 = Math.Atan2(y2 - cy, x2 - cx) * 180 / Math.PI, sw = a2 - a1; if (sweep && sw < 0) sw += 360; if (!sweep && sw > 0) sw -= 360; var c = P(cx, cy); p.AddArc(c.X - r * s, c.Y - r * s, 2 * r * s, 2 * r * s, (float)a1, (float)sw);
    }
}
}

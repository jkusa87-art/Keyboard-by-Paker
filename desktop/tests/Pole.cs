using System; using System.Drawing; using System.IO; using System.Windows.Forms;
/// <summary>Okienko próbne: zwykłe pole i pole hasła. Każdą zmianę zapisuje do pliku.</summary>
static class Pole {
    [STAThread] static void Main(string[] a) {
        var f = new Form { Text = "Pole probne", StartPosition = FormStartPosition.Manual, Location = new Point(40, 20), ClientSize = new Size(620, 200), TopMost = false }; var t = new TextBox { Multiline = true, Bounds = new Rectangle(10, 10, 600, 110), Font = new Font("Segoe UI", 14) }; var p = new TextBox { UseSystemPasswordChar = true, Bounds = new Rectangle(10, 140, 600, 40), Font = new Font("Segoe UI", 14) };
        Action save = () => { try { File.WriteAllText(a[0], t.Text + "\u0001" + p.Text); } catch { } }; t.TextChanged += (o, e) => save(); p.TextChanged += (o, e) => save(); f.Controls.Add(t); f.Controls.Add(p); var c = new Timer { Interval = 100 }; c.Tick += (o, e) => { if (!File.Exists(a[0] + ".cmd")) return; try { var x = File.ReadAllText(a[0] + ".cmd"); File.Delete(a[0] + ".cmd"); t.Text = x; p.Text = ""; t.Focus(); t.SelectionStart = x.Length; save(); } catch { } }; c.Start(); save(); Application.Run(f);
    }
}

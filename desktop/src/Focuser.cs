using System; using System.Collections.Concurrent; using System.Diagnostics; using System.Drawing; using System.Runtime.InteropServices; using System.Threading; using System.Windows.Automation; using System.Windows.Automation.Text; using System.Windows.Forms;
namespace PakerKeyboard {
/// <summary>Wie, w jakim polu stoi kursor: czy to hasło, co jest przed kursorem i czy dotknięto pola tekstowego. Nie czyta klawiszy z fizycznej klawiatury, zauważa tylko, że ktoś jej użył.</summary>
sealed class Focuser : NativeWindow {
    public struct Info { public bool Secret, Plain, Whole; public string Before; }
    static readonly BlockingCollection<Action> q = new BlockingCollection<Action>(); static KeyboardForm form; static int asked; static string field; /* spóźnione zgłoszenie tego samego pola nie może przerwać słowa */ static int touchAt = -99999; static Point touchPt; Native.HookProc hook; IntPtr hh; static readonly int me = Process.GetCurrentProcess().Id;
    public Focuser(KeyboardForm f) {
        form = f; var t = new Thread(() => { foreach (var a in q.GetConsumingEnumerable()) try { a(); } catch { } }) { IsBackground = true, Name = "pole" }; t.SetApartmentState(ApartmentState.MTA); t.Start();
        q.Add(() => Automation.AddAutomationFocusChangedEventHandler((o, e) => { string id = null; try { id = string.Join(".", ((AutomationElement)o).GetRuntimeId()); } catch { } if (id != null && id == field) return; field = id; Post(() => form.FieldReset()); Ask(60); }));
        hook = Mouse; hh = Native.SetWindowsHookEx(14, hook, Native.GetModuleHandle(null), 0); CreateHandle(new CreateParams { Parent = new IntPtr(-3) }); var r = new[] { new RID { page = 1, usage = 6, flags = 0x100, h = Handle } }; RegisterRawInputDevices(r, 1, Marshal.SizeOf(typeof(RID)));
    }
    static void Post(Action a) { try { if (form.IsHandleCreated) form.BeginInvoke(a); } catch (InvalidOperationException) { } }
    [StructLayout(LayoutKind.Sequential)] struct RID { public ushort page, usage; public uint flags; public IntPtr h; }
    [StructLayout(LayoutKind.Sequential)] struct RIH { public uint type, size; public IntPtr dev, w; }
    [DllImport("user32.dll")] static extern bool RegisterRawInputDevices(RID[] r, uint n, int size);
    [DllImport("user32.dll")] static extern uint GetRawInputData(IntPtr h, uint cmd, out RIH d, ref uint size, int hs);
    protected override void WndProc(ref Message m) { if (m.Msg == 0xFF) { uint n = (uint)Marshal.SizeOf(typeof(RIH)); if (GetRawInputData(m.LParam, 0x10000005, out var d, ref n, (int)n) != uint.MaxValue && d.dev != IntPtr.Zero && form.Visible) { form.FieldReset(); Ask(500); } } base.WndProc(ref m); }
    IntPtr Mouse(int c, IntPtr w, IntPtr l) {
        if (c >= 0 && (int)w == 0x201) { var d = (Native.MSLL)Marshal.PtrToStructure(l, typeof(Native.MSLL)); bool touch = ((long)d.extra & 0xFFFFFF80L) == 0xFF515780L; if (!(form.Visible && form.Bounds.Contains(d.pt))) { if (form.Visible) Post(() => form.FieldReset()); if (touch) { touchAt = Environment.TickCount; touchPt = d.pt; } if (form.Visible || touch) Ask(180); } }
        return Native.CallNextHookEx(hh, c, w, l);
    }
    /// <summary>Sprawdza pole z małym opóźnieniem; kilka próśb pod rząd daje jedno sprawdzenie.</summary>
    public static void Ask(int delay = 0) { int n = Interlocked.Increment(ref asked); q.Add(() => { if (delay > 0) Thread.Sleep(delay); if (n != asked) return; Look(); }); }
    static void Look() {
        var e = AutomationElement.FocusedElement; if (e == null) return; var c = e.Current; if (c.ProcessId == me) return; bool edit = c.ControlType == ControlType.Edit || c.ControlType == ControlType.Document || c.ControlType == ControlType.ComboBox; string cls = c.ClassName ?? ""; var i = new Info { Secret = c.IsPassword, Plain = cls.StartsWith("Omnibox", StringComparison.Ordinal) || cls == "ConsoleWindowClass" || cls == "TermControl" };
        if (!i.Secret && e.TryGetCurrentPattern(TextPattern.Pattern, out var o)) try { var s = ((TextPattern)o).GetSelection(); if (s.Length > 0) { var r = s[0].Clone(); r.MoveEndpointByRange(TextPatternRangeEndpoint.End, s[0], TextPatternRangeEndpoint.Start); int back = r.MoveEndpointByUnit(TextPatternRangeEndpoint.Start, TextUnit.Character, -120); string t = r.GetText(400).Replace("\r\n", "\n").Replace('\r', '\n').Replace('\u00a0', ' '); i.Before = t; i.Whole = back > -120; } } catch { }
        bool open = !form.Visible && Prefs.On("touch") && Environment.TickCount - touchAt < 1500 && edit && c.IsEnabled; if (open) try { open = c.BoundingRectangle.Contains(touchPt.X, touchPt.Y); } catch { } Post(() => { if (open) form.Open(); form.FieldInfo(i); });
    }
}
}

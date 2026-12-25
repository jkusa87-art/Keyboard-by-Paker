using System; using System.Collections.Generic; using System.Drawing; using System.Runtime.InteropServices; using System.Text;
namespace PakerKeyboard {
static class Native {
    [StructLayout(LayoutKind.Sequential)] public struct KEYBDINPUT { public ushort vk, scan; public uint flags, time; public IntPtr extra; }
    [StructLayout(LayoutKind.Sequential)] public struct MOUSEINPUT { public int dx, dy; public uint data, flags, time; public IntPtr extra; }
    [StructLayout(LayoutKind.Explicit)] public struct UNION { [FieldOffset(0)] public MOUSEINPUT mi; [FieldOffset(0)] public KEYBDINPUT ki; }
    [StructLayout(LayoutKind.Sequential)] public struct INPUT { public uint type; public UNION u; }
    [StructLayout(LayoutKind.Sequential)] public struct MSLL { public Point pt; public uint data, flags, time; public IntPtr extra; }
    [DllImport("user32.dll", SetLastError = true)] public static extern uint SendInput(uint n, INPUT[] p, int size);
    [DllImport("user32.dll")] public static extern IntPtr GetForegroundWindow();
    [DllImport("user32.dll")] public static extern uint GetWindowThreadProcessId(IntPtr h, out uint pid);
    [DllImport("user32.dll")] public static extern bool ShowWindow(IntPtr h, int c);
    [DllImport("user32.dll")] public static extern bool SetWindowPos(IntPtr h, IntPtr after, int x, int y, int cx, int cy, uint f);
    [DllImport("user32.dll")] public static extern bool EnableMouseInPointer(bool on);
    [DllImport("user32.dll")] public static extern bool AddClipboardFormatListener(IntPtr h);
    [DllImport("user32.dll")] public static extern bool RemoveClipboardFormatListener(IntPtr h);
    [DllImport("user32.dll", CharSet = CharSet.Unicode)] public static extern uint RegisterClipboardFormat(string s);
    [DllImport("user32.dll")] public static extern bool IsClipboardFormatAvailable(uint f);
    [DllImport("user32.dll")] public static extern bool SetWindowFeedbackSetting(IntPtr h, int f, uint fl, uint size, ref int v);
    [DllImport("user32.dll", CharSet = CharSet.Unicode)] public static extern uint RegisterWindowMessage(string s);
    [DllImport("user32.dll")] public static extern bool PostMessage(IntPtr h, uint m, IntPtr w, IntPtr l);
    public delegate IntPtr HookProc(int c, IntPtr w, IntPtr l);
    [DllImport("user32.dll", SetLastError = true)] public static extern IntPtr SetWindowsHookEx(int id, HookProc p, IntPtr mod, uint thr);
    [DllImport("user32.dll")] public static extern IntPtr CallNextHookEx(IntPtr h, int c, IntPtr w, IntPtr l);
    [DllImport("user32.dll")] public static extern bool UnhookWindowsHookEx(IntPtr h);
    [DllImport("kernel32.dll", CharSet = CharSet.Unicode)] public static extern IntPtr GetModuleHandle(string n);
    [DllImport("user32.dll")] static extern uint GetDpiForWindow(IntPtr h); public static float Scale(IntPtr h) { try { return GetDpiForWindow(h) / 96f; } catch { return 1; } }
    [DllImport("dwmapi.dll")] public static extern int DwmSetWindowAttribute(IntPtr h, int a, ref int v, int s);
    [DllImport("winmm.dll", CharSet = CharSet.Unicode)] public static extern bool PlaySound(string s, IntPtr h, uint f);
}
/// <summary>Wysyła znaki i klawisze do programu, w którym stoi kursor.</summary>
static class Sender {
    public static readonly HashSet<ushort> Held = new HashSet<ushort>(); // Ctrl, Alt, Win naciśnięte „na raz”
    static Native.INPUT Key(ushort vk, ushort scan, uint f) => new Native.INPUT { type = 1, u = new Native.UNION { ki = new Native.KEYBDINPUT { vk = vk, scan = scan, flags = f } } };
    static void Vk(List<Native.INPUT> l, ushort vk) { uint x = vk >= 0x21 && vk <= 0x2E || vk == 0x5B ? 1u : 0u; l.Add(Key(vk, 0, x)); l.Add(Key(vk, 0, x | 2)); }
    static void Text(List<Native.INPUT> l, string s) { foreach (char c in s.Replace("\r\n", "\n")) { if (c == '\n') { Vk(l, 0x0D); continue; } if (c == '\t') { Vk(l, 9); continue; } l.Add(Key(0, c, 4)); l.Add(Key(0, c, 6)); } }
    static void Go(List<Native.INPUT> l) { for (int i = 0; i < l.Count; i += 400) { var a = l.GetRange(i, Math.Min(400, l.Count - i)).ToArray(); Native.SendInput((uint)a.Length, a, Marshal.SizeOf(typeof(Native.INPUT))); } }
    public static void Type(string s) => Swap(0, s);
    /// <summary>Kasuje n znaków i wpisuje tekst jednym poleceniem, żeby nic nie weszło między.</summary>
    public static System.Action<int, string> Capture; // próby bez Windows
    public static void Swap(int n, string s) { if (Capture != null) { Capture(n, s); return; } var l = new List<Native.INPUT>(); for (int i = 0; i < n; i++) Vk(l, 8); Text(l, s); Go(l); }
    public static void Press(ushort vk, params ushort[] mods) {
        if (Capture != null) { Capture(vk == 8 ? 1 : 0, vk == 8 ? "" : "<" + string.Join("+", new List<ushort>(mods).ConvertAll(x => x.ToString("X"))) + (Held.Count > 0 ? "h" : "") + ":" + vk.ToString("X") + ">"); Held.Clear(); return; }
        var l = new List<Native.INPUT>(); var m = new List<ushort>(mods); foreach (var h in Held) if (!m.Contains(h)) m.Add(h); foreach (var x in m) l.Add(Key(x, 0, x == 0x5B ? 1u : 0)); Vk(l, vk); m.Reverse(); foreach (var x in m) l.Add(Key(x, 0, (x == 0x5B ? 1u : 0) | 2)); Held.Clear(); Go(l);
    }
}
}

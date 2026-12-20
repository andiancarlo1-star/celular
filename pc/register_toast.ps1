$ErrorActionPreference = 'Stop'
$exe = 'D:\AD\SISTEMAS\CHARGELINK\pc\ChargeLinkDesktop.exe'
$ico = 'D:\AD\SISTEMAS\CHARGELINK\pc\chargelink_icon.ico'
$lnk = Join-Path $env:APPDATA 'Microsoft\Windows\Start Menu\Programs\ChargeLink.lnk'

$ws = New-Object -ComObject WScript.Shell
$s = $ws.CreateShortcut($lnk)
$s.TargetPath = $exe
$s.WorkingDirectory = (Split-Path $exe)
$s.IconLocation = $ico
$s.Description = 'ChargeLink - avisos de bateria del celular'
$s.Save()

Add-Type -TypeDefinition @'
using System;
using System.Runtime.InteropServices;

public static class ToasterReg {
    [DllImport("shell32.dll", CharSet=CharSet.Unicode)]
    static extern int SHGetPropertyStoreFromParsingName(string path, IntPtr pbc, uint flags, ref Guid riid, out IntPtr ppv);

    [ComImport, Guid("886d8eeb-8cf2-4446-8d02-cdba1dbdcf99"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    interface IPropertyStore {
        void GetCount(out uint cProps);
        void GetAt(uint iProp, out PKEY pkey);
        void GetValue(ref PKEY key, out PV pv);
        void SetValue(ref PKEY key, ref PV pv);
        void Commit();
    }

    [StructLayout(LayoutKind.Sequential)]
    struct PKEY { public Guid fmtid; public uint pid; }

    [StructLayout(LayoutKind.Explicit)]
    struct PV {
        [FieldOffset(0)] public ushort vt;
        [FieldOffset(8)] public IntPtr pwszVal;
    }

    static readonly Guid IID_IPropertyStore = new Guid("886d8eeb-8cf2-4446-8d02-cdba1dbdcf99");

    public static void Set(string lnkPath, string aumid) {
        Guid riid = IID_IPropertyStore;
        IntPtr ppv;
        int hr = SHGetPropertyStoreFromParsingName(lnkPath, IntPtr.Zero, 2 /*GPS_READWRITE*/, ref riid, out ppv);
        if (hr != 0) throw new Exception("SHGetPropertyStoreFromParsingName hr=" + hr + " (0x" + hr.ToString("X8") + ")");
        IPropertyStore ps = (IPropertyStore)Marshal.GetObjectForIUnknown(ppv);
        PKEY pk = new PKEY();
        pk.fmtid = new Guid("9f4c2855-9f79-4b39-a8d0-e1d42de1d5f3");
        pk.pid = 5; // PKEY_AppUserModel_ID
        PV pv = new PV();
        pv.vt = 31; // VT_LPWSTR
        pv.pwszVal = Marshal.StringToCoTaskMemUni(aumid);
        ps.SetValue(ref pk, ref pv);
        ps.Commit();
        Marshal.FreeCoTaskMem(pv.pwszVal);
        Marshal.ReleaseComObject(ps);
        Marshal.Release(ppv);
        Console.WriteLine("AUMID='" + aumid + "' establecido en " + lnkPath);
    }
}
'@

[ToasterReg]::Set($lnk, 'ChargeLink')
Write-Output 'OK_AUMID'
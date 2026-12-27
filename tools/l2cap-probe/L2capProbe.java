import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Set;

/**
 * L2CAP PSM probe for classic BR/EDR (runs on the phone via adb app_process / shell UID,
 * where hidden Bluetooth APIs may be reachable).
 * Tries several strategies to obtain BluetoothAdapter (in app_process getDefaultAdapter() is null
 * because BluetoothFrameworkInitializer is not initialized).
 * Then sweeps dynamic PSMs 0x1001..0x1033 (odd), listens for a greeting on open channels.
 * Read-only: connects and listens, sends nothing.
 */
public class L2capProbe {
    private static volatile boolean watchdogArmed = true;

    private static void startWatchdog(final int seconds) {
        Thread w = new Thread(new Runnable() {
            public void run() {
                try { Thread.sleep(seconds * 1000L); } catch (InterruptedException e) { return; }
                if (!watchdogArmed) return;
                System.out.println("WATCHDOG: still running after " + seconds + "s, thread dump:");
                for (java.util.Map.Entry<Thread, StackTraceElement[]> e : Thread.getAllStackTraces().entrySet()) {
                    System.out.println("Thread " + e.getKey().getName() + " [" + e.getKey().getState() + "]");
                    for (StackTraceElement el : e.getValue()) System.out.println("    at " + el);
                }
                System.out.flush();
                Runtime.getRuntime().halt(3);
            }
        });
        w.setDaemon(true);
        w.start();
    }

    public static void main(String[] args) {
        try {
            System.setOut(new java.io.PrintStream(
                    new java.io.FileOutputStream(java.io.FileDescriptor.out), true, "UTF-8"));
        } catch (Throwable t) {
            System.out.println("setOut error: " + t);
        }
        startWatchdog(25);
        System.out.println("L2capProbe start (buffered=false)");
        // BluetoothAdapter has: mMainHandler = new Handler(Looper.getMainLooper()) -> main Looper must exist
        try {
            Class<?> looperCls = Class.forName("android.os.Looper");
            try {
                looperCls.getMethod("prepareMainLooper").invoke(null);
                System.out.println("Looper.prepareMainLooper -> OK");
            } catch (Throwable t1) {
                System.out.println("prepareMainLooper failed: " + describe(t1) + " — trying prepare()");
                looperCls.getMethod("prepare").invoke(null);
                System.out.println("Looper.prepare -> OK (fallback)");
            }
        } catch (Throwable t) {
            System.out.println("Looper setup error: " + describe(t));
        }
        try {
            run(args);
        } catch (Throwable t) {
            System.out.println("FATAL: " + describe(t));
        }
        System.out.println("L2capProbe finished");
        System.out.flush();
        Runtime.getRuntime().halt(0);
    }

    private static String describe(Throwable t) {
        Throwable c = t;
        while (c instanceof InvocationTargetException && c.getCause() != null) c = c.getCause();
        StringBuilder sb = new StringBuilder();
        sb.append(c.getClass().getName()).append(": ").append(c.getMessage());
        if (t != c) sb.append(" [wrapped in ").append(t.getClass().getSimpleName()).append("]");
        StackTraceElement[] st = c.getStackTrace();
        for (int i = 0; i < Math.min(4, st.length); i++) {
            sb.append("\n      at ").append(st[i].toString());
        }
        return sb.toString();
    }

    private static Object getAdapter() {
        // 0) init BluetoothFrameworkInitializer like ActivityThread does, then getDefaultAdapter()
        try {
            Class<?> bfi = Class.forName("android.bluetooth.BluetoothFrameworkInitializer");
            Class<?> bsmCls = Class.forName("android.os.BluetoothServiceManager");
            Object bsm = bsmCls.getDeclaredConstructor().newInstance();
            bfi.getMethod("setBluetoothServiceManager", bsmCls).invoke(null, bsm);
            System.out.println("adapter strategy4 (BFI init) -> OK");
            Class<?> ac = Class.forName("android.bluetooth.BluetoothAdapter");
            Object a = ac.getMethod("getDefaultAdapter").invoke(null);
            System.out.println("adapter strategy4 getDefaultAdapter -> " + (a != null ? "OK" : "null"));
            if (a != null) return a;
        } catch (Throwable t) {
            System.out.println("adapter strategy4 error: " + describe(t));
        }

        // 1) public getDefaultAdapter()
        try {
            Class<?> ac = Class.forName("android.bluetooth.BluetoothAdapter");
            Object a = ac.getMethod("getDefaultAdapter").invoke(null);
            System.out.println("adapter strategy1 (getDefaultAdapter) -> " + (a != null ? "OK" : "null"));
            if (a != null) return a;
        } catch (Throwable t) {
            System.out.println("adapter strategy1 error: " + describe(t));
        }

        // 2) ServiceManager("bluetooth_manager") + IBluetoothManager.Stub.asInterface + hidden ctor
        try {
            Class<?> sm = Class.forName("android.os.ServiceManager");
            Object binder = sm.getMethod("getService", String.class).invoke(null, "bluetooth_manager");
            System.out.println("adapter strategy2 binder -> " + (binder != null ? "OK" : "null"));
            if (binder != null) {
                Class<?> stub = Class.forName("android.bluetooth.IBluetoothManager$Stub");
                Object mgr = stub.getMethod("asInterface", Class.forName("android.os.IBinder")).invoke(null, binder);
                System.out.println("adapter strategy2 manager -> " + (mgr != null ? "OK" : "null"));
                Class<?> attrCls = Class.forName("android.content.AttributionSource");
                Object attr = attrCls.getMethod("myAttributionSource").invoke(null);
                System.out.println("adapter strategy2 attribution -> " + (attr != null ? "OK" : "null"));
                Class<?> ac = Class.forName("android.bluetooth.BluetoothAdapter");
                Class<?> ibmCls = Class.forName("android.bluetooth.IBluetoothManager");
                Constructor<?> ctor = ac.getDeclaredConstructor(ibmCls, attrCls);
                ctor.setAccessible(true);
                Object a = ctor.newInstance(mgr, attr);
                System.out.println("adapter strategy2 ctor -> " + (a != null ? "OK" : "null"));
                if (a != null) return a;
            }
        } catch (Throwable t) {
            System.out.println("adapter strategy2 error: " + describe(t));
        }

        // 3) ActivityThread.systemMain() -> context.getSystemService("bluetooth") -> BluetoothManager.getAdapter()
        try {
            Class<?> at = Class.forName("android.app.ActivityThread");
            Object thread = at.getMethod("systemMain").invoke(null);
            Object ctx = at.getMethod("getSystemContext").invoke(thread);
            Class<?> ctxCls = Class.forName("android.content.Context");
            Object manager = ctxCls.getMethod("getSystemService", String.class).invoke(ctx, "bluetooth");
            System.out.println("adapter strategy3 BluetoothManager -> " + (manager != null ? "OK" : "null"));
            if (manager != null) {
                Class<?> bmCls = Class.forName("android.bluetooth.BluetoothManager");
                Object a = bmCls.getMethod("getAdapter").invoke(manager);
                System.out.println("adapter strategy3 adapter -> " + (a != null ? "OK" : "null"));
                if (a != null) return a;
            }
        } catch (Throwable t) {
            System.out.println("adapter strategy3 error: " + describe(t));
        }
        return null;
    }

    private static void run(String[] args) throws Exception {
        System.out.println("getting adapter...");
        Object adapter = getAdapter();
        if (adapter == null) {
            System.out.println("no bluetooth adapter (all strategies failed)");
            return;
        }
        System.out.println("adapter obtained, getting device...");
        Class<?> adapterCls = adapter.getClass();
        String targetMac = args.length > 0 ? args[0].trim() : null;
        Object device = null;
        if (targetMac != null && !targetMac.isEmpty()) {
            try {
                device = adapterCls.getMethod("getRemoteDevice", String.class).invoke(adapter, targetMac);
                System.out.println("using MAC from args: " + targetMac);
            } catch (Throwable t) {
                System.out.println("getRemoteDevice error: " + describe(t));
            }
        } else {
            try {
                Object bonded = adapterCls.getMethod("getBondedDevices").invoke(adapter);
                if (bonded instanceof Set) {
                    for (Object d : (Set<?>) bonded) {
                        Class<?> dc = d.getClass();
                        String name = null;
                        String mac = null;
                        try { name = (String) dc.getMethod("getName").invoke(d); } catch (Throwable t) {}
                        try { mac = (String) dc.getMethod("getAddress").invoke(d); } catch (Throwable t) {}
                        System.out.println("bonded: " + name + " | " + mac);
                        if (name != null && name.toLowerCase().contains("xiaomi speaker")) device = d;
                    }
                }
            } catch (Throwable t) {
                System.out.println("getBondedDevices error: " + describe(t));
                System.out.println("Tip: put the speaker MAC into l2cap_mac.txt next to the bat (e.g. AA:BB:CC:DD:EE:FF)");
            }
        }
        if (device == null) {
            System.out.println("target device not found");
            return;
        }
        watchdogArmed = false; // adapter + device ok, now the sweep runs
        Class<?> devCls = Class.forName("android.bluetooth.BluetoothDevice");
        Method createL2cap;
        try {
            createL2cap = devCls.getMethod("createL2capSocket", int.class);
        } catch (Throwable t) {
            System.out.println("no createL2capSocket: " + describe(t));
            return;
        }
        Class<?> sockCls = Class.forName("android.bluetooth.BluetoothSocket");
        Method connect = sockCls.getMethod("connect");
        Method close = sockCls.getMethod("close");
        Method getIn = sockCls.getMethod("getInputStream");

        int opened = 0;
        for (int psm = 0x1001; psm <= 0x1033; psm += 2) {
            String result;
            Object s = null;
            try {
                s = createL2cap.invoke(device, psm);
                connect.invoke(s);
                result = "OPEN";
            } catch (InvocationTargetException ite) {
                Throwable c = ite.getCause();
                result = c.getClass().getSimpleName() + ": " + c.getMessage();
            } catch (Throwable t) {
                result = t.getClass().getSimpleName() + ": " + t.getMessage();
            }
            System.out.println("PSM 0x" + Integer.toHexString(psm) + ": " + result);
            if ("OPEN".equals(result) && s != null) {
                opened++;
                try {
                    InputStream in = (InputStream) getIn.invoke(s);
                    long deadline = System.currentTimeMillis() + 1200;
                    byte[] buf = new byte[512];
                    int total = 0;
                    while (System.currentTimeMillis() < deadline) {
                        int avail = in.available();
                        if (avail > 0) {
                            int n = in.read(buf, 0, Math.min(avail, buf.length));
                            if (n > 0) {
                                StringBuilder hex = new StringBuilder();
                                StringBuilder asc = new StringBuilder();
                                for (int i = 0; i < n; i++) {
                                    hex.append(String.format("%02X ", buf[i]));
                                    int v = buf[i] & 0xFF;
                                    asc.append(v >= 32 && v < 127 ? (char) v : '.');
                                }
                                System.out.println("  RX(" + n + "): " + hex);
                                System.out.println("  ASCII: " + asc);
                                total += n;
                            }
                        } else {
                            try { Thread.sleep(50); } catch (InterruptedException ie) {}
                        }
                    }
                    if (total == 0) System.out.println("  (silence)");
                } catch (Throwable t) {
                    System.out.println("  read error: " + t);
                }
            }
            if (s != null) {
                try { close.invoke(s); } catch (Throwable t) {}
            }
        }
        System.out.println("done, opened=" + opened);
    }
}

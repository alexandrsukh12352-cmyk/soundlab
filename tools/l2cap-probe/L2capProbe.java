import java.io.InputStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Set;

/**
 * L2CAP PSM probe for classic BR/EDR (runs on the phone via adb app_process / shell UID,
 * where the hidden BluetoothDevice.createL2capSocket(int) API is available).
 * Sweeps dynamic PSMs 0x1001..0x1033 (odd), listens for a greeting on open channels.
 * Read-only: connects and listens, sends nothing.
 */
public class L2capProbe {
    public static void main(String[] args) {
        try {
            run(args);
        } catch (Throwable t) {
            System.out.println("FATAL: " + t);
            t.printStackTrace(System.out);
        }
    }

    private static void run(String[] args) throws Exception {
        System.out.println("L2capProbe start");
        Class<?> adapterCls = Class.forName("android.bluetooth.BluetoothAdapter");
        Object adapter = adapterCls.getMethod("getDefaultAdapter").invoke(null);
        if (adapter == null) {
            System.out.println("no bluetooth adapter");
            return;
        }
        Object bonded = adapterCls.getMethod("getBondedDevices").invoke(adapter);
        String targetMac = args.length > 0 ? args[0].trim() : null;
        Object device = null;
        if (bonded instanceof Set) {
            for (Object d : (Set<?>) bonded) {
                Class<?> dc = d.getClass();
                String name = null;
                String mac = null;
                try { name = (String) dc.getMethod("getName").invoke(d); } catch (Throwable t) {}
                try { mac = (String) dc.getMethod("getAddress").invoke(d); } catch (Throwable t) {}
                System.out.println("bonded: " + name + " | " + mac);
                if (targetMac == null) {
                    if (name != null && name.toLowerCase().contains("xiaomi speaker")) device = d;
                } else if (mac != null && mac.equalsIgnoreCase(targetMac)) {
                    device = d;
                }
            }
        }
        if (device == null) {
            System.out.println("target device not found");
            return;
        }
        Class<?> devCls = Class.forName("android.bluetooth.BluetoothDevice");
        Method createL2cap;
        try {
            createL2cap = devCls.getMethod("createL2capSocket", int.class);
        } catch (Throwable t) {
            System.out.println("no createL2capSocket: " + t);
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

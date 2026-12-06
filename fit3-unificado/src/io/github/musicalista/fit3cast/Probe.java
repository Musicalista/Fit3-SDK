package io.github.musicalista.fit3cast;

import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothGatt;
import android.bluetooth.BluetoothGattCallback;
import android.bluetooth.BluetoothGattCharacteristic;
import android.bluetooth.BluetoothGattDescriptor;
import android.bluetooth.BluetoothGattService;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothProfile;
import android.bluetooth.BluetoothStatusCodes;
import android.bluetooth.le.BluetoothLeScanner;
import android.bluetooth.le.ScanCallback;
import android.bluetooth.le.ScanRecord;
import android.bluetooth.le.ScanResult;
import android.bluetooth.le.ScanSettings;
import android.content.Context;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.ParcelUuid;
import android.os.SystemClock;
import java.util.Locale;
import java.util.UUID;

final class Probe {
    interface Listener {
        void state(String message, boolean connected, boolean busy);
        void result(String report);
    }

    private static final UUID SERVICE = uuid("fff0");
    private static final UUID DATA = uuid("fff1");
    private static final UUID STATS = uuid("fff2");
    private static final UUID CCC = uuid("2902");
    private static final long PHASE_MS = 6000;
    private static final long STATS_DRAIN_MS = 1300;

    private enum Stage { IDLE, SCANNING, CONNECTING, MTU, DISCOVERING, SUBSCRIBING,
        READY, RESETTING, SENDING, DRAINING }

    private final Context context;
    private final Listener listener;
    private final HandlerThread thread = new HandlerThread("Fit3 Cast BLE");
    private final Handler worker;
    private final StringBuilder report = new StringBuilder();
    private final Runnable pumpTask = this::pump;
    private final Runnable finishTask = this::finishPhase;
    private final Runnable stopSendingTask = this::drain;
    private final Runnable handshakeTimeout = () -> fail("Connection timed out. Reopen Cast Probe and retry.");
    private final Runnable writeTimeout = () -> failWithReport("Bluetooth stopped accepting writes. Reconnect to retry.");
    private final Runnable scanTimeout = () -> fail("Cast Probe not found. Open it on the watch and try again.");

    private Stage stage = Stage.IDLE;
    private BluetoothLeScanner scanner;
    private ScanCallback scanCallback;
    private BluetoothGatt gatt;
    private BluetoothGattCharacteristic data;
    private BluetoothGattCharacteristic stats;
    private int mtu;
    private int txPhy;
    private int[] sizes;
    private int phase;
    private int sequence;
    private int writeRetries;
    private byte[] packet;
    private long startedAt;
    private long stoppedAt;
    private long receivedBytes;
    private long lost;
    private long maxPacket;
    private long fillUs10;
    private boolean receivedStats;
    private boolean inFlight;
    private boolean readingStats;
    private double bestRate;
    private int bestSize;

    Probe(Context context, Listener listener) {
        this.context = context.getApplicationContext();
        this.listener = listener;
        thread.start();
        worker = new Handler(thread.getLooper());
    }

    void connect() { worker.post(this::scan); }
    void disconnect() { worker.post(() -> fail("Disconnected.")); }
    void test() { worker.post(this::startTest); }
    void close() {
        worker.post(() -> {
            resetLink();
            thread.quitSafely();
        });
    }

    private void scan() {
        resetLink();
        try {
            BluetoothManager manager = context.getSystemService(BluetoothManager.class);
            scanner = manager == null || manager.getAdapter() == null ? null
                    : manager.getAdapter().getBluetoothLeScanner();
            if (scanner == null) {
                fail("Turn Bluetooth on first.");
                return;
            }
            stage = Stage.SCANNING;
            scanCallback = new ScanCallback() {
                @Override public void onScanResult(int type, ScanResult result) {
                    ScanRecord record = result.getScanRecord();
                    if (record == null) return;
                    if ("Fit3 Cast".equals(record.getDeviceName()) || (record.getServiceUuids() != null
                            && record.getServiceUuids().contains(new ParcelUuid(SERVICE)))) {
                        worker.post(() -> {
                            if (scanCallback == this && stage == Stage.SCANNING) open(result.getDevice());
                        });
                    }
                }

                @Override public void onScanFailed(int code) {
                    worker.post(() -> {
                        if (scanCallback == this) fail("Bluetooth scan failed (" + code + ").");
                    });
                }
            };
            scanner.startScan(null, new ScanSettings.Builder()
                    .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(), scanCallback);
            listener.state("Looking for Cast Probe…", false, true);
            worker.postDelayed(scanTimeout, 20000);
        } catch (SecurityException e) {
            fail("Allow Bluetooth and location access to find the watch.");
        }
    }

    private void open(BluetoothDevice device) {
        endScan();
        mtu = 23;
        txPhy = BluetoothDevice.PHY_LE_1M;
        stage = Stage.CONNECTING;
        listener.state("Connecting…", false, true);
        try {
            gatt = device.connectGatt(context, false, new Callbacks(),
                    BluetoothDevice.TRANSPORT_LE, BluetoothDevice.PHY_LE_1M_MASK, worker);
            if (gatt == null) {
                fail("Could not open the Bluetooth connection.");
                return;
            }
            worker.postDelayed(handshakeTimeout, 12000);
        } catch (SecurityException e) {
            fail("Allow Bluetooth access to connect to the watch.");
        }
    }

    private void discover() {
        stage = Stage.DISCOVERING;
        if (!gatt.discoverServices()) fail("Could not read the watch’s Bluetooth services.");
    }

    private void subscribe(BluetoothGatt session) {
        BluetoothGattService service = session.getService(SERVICE);
        data = service == null ? null : service.getCharacteristic(DATA);
        stats = service == null ? null : service.getCharacteristic(STATS);
        if (data == null || stats == null || (data.getProperties()
                & BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) == 0) {
            fail("Cast Probe service is missing or incompatible.");
            return;
        }
        BluetoothGattDescriptor ccc = stats.getDescriptor(CCC);
        if (ccc == null || !session.setCharacteristicNotification(stats, true)) {
            fail("The watch cannot report received bytes.");
            return;
        }
        stage = Stage.SUBSCRIBING;
        if (!enableNotifications(session, ccc)) fail("Could not enable watch statistics.");
    }

    @SuppressWarnings("deprecation")
    private boolean enableNotifications(BluetoothGatt session, BluetoothGattDescriptor descriptor) {
        byte[] value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE;
        if (Build.VERSION.SDK_INT >= 33) {
            return session.writeDescriptor(descriptor, value) == BluetoothStatusCodes.SUCCESS;
        }
        descriptor.setValue(value);
        return session.writeDescriptor(descriptor);
    }

    private void startTest() {
        if (stage != Stage.READY) return;
        sizes = Packets.sizes(mtu);
        phase = 0;
        bestRate = 0;
        bestSize = 0;
        report.setLength(0);
        report.append(String.format(Locale.US, "%s %s · Android %s%nATT MTU %d · TX PHY %s%n",
                Build.MANUFACTURER, Build.MODEL, Build.VERSION.RELEASE, mtu,
                txPhy == BluetoothDevice.PHY_LE_2M ? "2M" : "1M"));
        gatt.requestConnectionPriority(BluetoothGatt.CONNECTION_PRIORITY_HIGH);
        startPhase();
    }

    private void startPhase() {
        stage = Stage.RESETTING;
        sequence = 0;
        writeRetries = 0;
        receivedBytes = 0;
        lost = 0;
        maxPacket = 0;
        fillUs10 = 0;
        receivedStats = false;
        packet = new byte[sizes[phase]];
        listener.state(String.format(Locale.US, "Testing %d-byte packets (%d/%d)…",
                packet.length, phase + 1, sizes.length), true, true);
        pump();
    }

    private void pump() {
        if (inFlight || (stage != Stage.SENDING && stage != Stage.RESETTING)) return;
        if (stage == Stage.SENDING && SystemClock.elapsedRealtime() - startedAt >= PHASE_MS) {
            drain();
            return;
        }
        byte[] value = Packets.RESET;
        if (stage == Stage.SENDING) {
            Packets.sequence(packet, sequence);
            value = packet;
        }
        if (write(value)) {
            writeRetries = 0;
            inFlight = true;
            worker.postDelayed(writeTimeout, 2300);
        } else if (++writeRetries <= 30) {
            worker.postDelayed(pumpTask, Math.min(12, writeRetries));
        } else {
            failWithReport("The Bluetooth write queue stopped accepting packets.");
        }
    }

    @SuppressWarnings("deprecation")
    private boolean write(byte[] value) {
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                return gatt.writeCharacteristic(data, value, BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE)
                        == BluetoothStatusCodes.SUCCESS;
            }
            data.setWriteType(BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE);
            data.setValue(value);
            return gatt.writeCharacteristic(data);
        } catch (SecurityException e) {
            return false;
        }
    }

    private void written(int status) {
        if (!inFlight) return;
        inFlight = false;
        worker.removeCallbacks(writeTimeout);
        if (status != BluetoothGatt.GATT_SUCCESS) {
            if (stage == Stage.RESETTING) {
                failWithReport("The watch rejected the benchmark reset (" + status + ").");
            } else {
                if (stage == Stage.SENDING) drain();
                report.append("Write rejected with status ").append(status).append(".\n");
            }
            return;
        }
        if (stage == Stage.RESETTING) {
            stage = Stage.SENDING;
            startedAt = SystemClock.elapsedRealtime();
            worker.postDelayed(stopSendingTask, PHASE_MS);
        } else {
            sequence++;
        }
        pump();
    }

    private void drain() {
        if (stage != Stage.SENDING) return;
        stage = Stage.DRAINING;
        stoppedAt = SystemClock.elapsedRealtime();
        worker.removeCallbacks(pumpTask);
        worker.removeCallbacks(stopSendingTask);
        worker.postDelayed(finishTask, STATS_DRAIN_MS);
    }

    private void acceptStats(byte[] value) {
        if ((stage != Stage.SENDING && stage != Stage.DRAINING)
                || value == null || value.length < Packets.STATS_BYTES) return;
        long bytes = Packets.readU32(value, 0);
        long packets = Packets.readU32(value, 4);
        long submitted = sequence + (inFlight ? 1L : 0L);
        if (bytes == 0 || bytes < receivedBytes || packets > submitted
                || bytes > submitted * packet.length) return;
        receivedStats = true;
        receivedBytes = bytes;
        lost = Packets.readU32(value, 8);
        maxPacket = Packets.readU32(value, 12);
        fillUs10 = Packets.readU32(value, 20) & 0x0fffffffL;
    }

    private void finishPhase() {
        if (inFlight) {
            worker.postDelayed(finishTask, 30);
            return;
        }
        if (!readingStats && (stats.getProperties() & BluetoothGattCharacteristic.PROPERTY_READ) != 0
                && gatt.readCharacteristic(stats)) {
            readingStats = true;
            worker.postDelayed(finishTask, 700);
            return;
        }
        completePhase();
    }

    private void completePhase() {
        if (stage != Stage.DRAINING) return;
        readingStats = false;
        worker.removeCallbacks(finishTask);
        long elapsed = Math.max(1, stoppedAt - startedAt);
        report.append(String.format(Locale.US, "%n%d B · phone %.1f kB/s",
                packet.length, sequence * (double) packet.length / elapsed));
        if (receivedStats) {
            double rate = receivedBytes / (double) elapsed;
            report.append(String.format(Locale.US, " · watch %.1f kB/s · %d gaps · max %d B%n",
                    rate, lost, maxPacket));
            if (fillUs10 > 0) report.append(String.format(Locale.US, "Watch display fill: %.1f ms%n",
                    fillUs10 / 10000.0));
            if (rate > bestRate && maxPacket == packet.length) {
                bestRate = rate;
                bestSize = packet.length;
            }
        } else {
            report.append(" · no confirmed watch statistics\n");
        }
        if (++phase < sizes.length) {
            startPhase();
        } else {
            if (bestSize > 0) report.append(String.format(Locale.US,
                    "%nBest measured: %.1f kB/s with %d-byte packets.", bestRate, bestSize));
            else report.append("\nNo packet size was confirmed by the watch.");
            stage = Stage.READY;
            gatt.requestConnectionPriority(BluetoothGatt.CONNECTION_PRIORITY_BALANCED);
            listener.result(report.toString());
            listener.state("Test complete.", true, false);
        }
    }

    private void failWithReport(String message) {
        if (report.length() > 0) listener.result(report.append("\n").append(message).toString());
        fail(message);
    }

    private void fail(String message) {
        resetLink();
        listener.state(message, false, false);
    }

    private void endScan() {
        worker.removeCallbacks(scanTimeout);
        try {
            if (scanner != null && scanCallback != null) scanner.stopScan(scanCallback);
        } catch (SecurityException ignored) {
            // Permission may have been revoked during scanning.
        }
        scanner = null;
        scanCallback = null;
    }

    private void resetLink() {
        endScan();
        worker.removeCallbacks(handshakeTimeout);
        worker.removeCallbacks(writeTimeout);
        worker.removeCallbacks(pumpTask);
        worker.removeCallbacks(stopSendingTask);
        worker.removeCallbacks(finishTask);
        stage = Stage.IDLE;
        inFlight = false;
        readingStats = false;
        if (gatt != null) {
            gatt.close();
            gatt = null;
        }
        data = null;
        stats = null;
    }

    private static UUID uuid(String shortId) {
        return UUID.fromString("0000" + shortId + "-0000-1000-8000-00805f9b34fb");
    }

    private final class Callbacks extends BluetoothGattCallback {
        @Override public void onConnectionStateChange(BluetoothGatt session, int status, int state) {
            if (session != gatt) return;
            if (status != BluetoothGatt.GATT_SUCCESS || state == BluetoothProfile.STATE_DISCONNECTED) {
                failWithReport("Bluetooth disconnected (" + status + "). Reopen Cast Probe and retry.");
            } else if (stage == Stage.CONNECTING && state == BluetoothProfile.STATE_CONNECTED) {
                session.requestConnectionPriority(BluetoothGatt.CONNECTION_PRIORITY_HIGH);
                session.setPreferredPhy(BluetoothDevice.PHY_LE_2M_MASK | BluetoothDevice.PHY_LE_1M_MASK,
                        BluetoothDevice.PHY_LE_2M_MASK | BluetoothDevice.PHY_LE_1M_MASK,
                        BluetoothDevice.PHY_OPTION_NO_PREFERRED);
                stage = Stage.MTU;
                if (!session.requestMtu(517)) discover();
            }
        }

        @Override public void onMtuChanged(BluetoothGatt session, int negotiated, int status) {
            if (session != gatt) return;
            if (status == BluetoothGatt.GATT_SUCCESS) mtu = Math.max(23, negotiated);
            if (stage == Stage.MTU) discover();
        }

        @Override public void onPhyUpdate(BluetoothGatt session, int tx, int rx, int status) {
            if (session == gatt && status == BluetoothGatt.GATT_SUCCESS) txPhy = tx;
        }

        @Override public void onServicesDiscovered(BluetoothGatt session, int status) {
            if (session != gatt || stage != Stage.DISCOVERING) return;
            if (status == BluetoothGatt.GATT_SUCCESS) subscribe(session);
            else fail("Service discovery failed (" + status + ").");
        }

        @Override public void onDescriptorWrite(BluetoothGatt session,
                BluetoothGattDescriptor descriptor, int status) {
            if (session != gatt || stage != Stage.SUBSCRIBING || !CCC.equals(descriptor.getUuid())) return;
            if (status != BluetoothGatt.GATT_SUCCESS) {
                fail("The watch rejected statistics notifications (" + status + ").");
                return;
            }
            worker.removeCallbacks(handshakeTimeout);
            stage = Stage.READY;
            listener.state("Connected · MTU " + mtu + ". Run a speed test.", true, false);
        }

        @Override public void onCharacteristicWrite(BluetoothGatt session,
                BluetoothGattCharacteristic characteristic, int status) {
            if (session == gatt && DATA.equals(characteristic.getUuid())) written(status);
        }

        @Override public void onCharacteristicChanged(BluetoothGatt session,
                BluetoothGattCharacteristic characteristic, byte[] value) {
            if (session == gatt && STATS.equals(characteristic.getUuid())) acceptStats(value);
        }

        @Override @SuppressWarnings("deprecation")
        public void onCharacteristicChanged(BluetoothGatt session, BluetoothGattCharacteristic characteristic) {
            onCharacteristicChanged(session, characteristic, characteristic.getValue());
        }

        @Override public void onCharacteristicRead(BluetoothGatt session,
                BluetoothGattCharacteristic characteristic, byte[] value, int status) {
            if (session != gatt || !readingStats || !STATS.equals(characteristic.getUuid())) return;
            if (status == BluetoothGatt.GATT_SUCCESS) acceptStats(value);
            completePhase();
        }

        @Override @SuppressWarnings("deprecation")
        public void onCharacteristicRead(BluetoothGatt session,
                BluetoothGattCharacteristic characteristic, int status) {
            onCharacteristicRead(session, characteristic, characteristic.getValue(), status);
        }
    }
}

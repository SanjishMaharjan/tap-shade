package app.tapshade;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.ContentValues;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.ImageFormat;
import android.graphics.SurfaceTexture;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CaptureRequest;
import android.hardware.camera2.params.OutputConfiguration;
import android.hardware.camera2.params.SessionConfiguration;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.media.Image;
import android.media.ImageReader;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.util.Size;
import android.view.Gravity;
import android.view.OrientationEventListener;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.util.Arrays;

/** A plain viewfinder whose shutter is the earbuds. Stays open across taps. */
public class CameraActivity extends Activity implements TextureView.SurfaceTextureListener {
    static volatile CameraActivity visible;

    private final Handler main = new Handler(Looper.getMainLooper());
    private TextureView preview;
    private TextView message;
    private OrientationEventListener orientation;
    private int deviceDegrees;
    private boolean front, started, opening;
    private int countdown;
    private CameraDevice camera;
    private CameraCaptureSession session;
    private ImageReader reader;
    private Surface surface;
    private CameraCharacteristics info;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        preview = new TextureView(this);
        preview.setSurfaceTextureListener(this);
        int width = getResources().getDisplayMetrics().widthPixels;
        root.addView(preview, new FrameLayout.LayoutParams(width, width * 4 / 3, Gravity.CENTER));

        message = Ui.bold(Ui.text(this, "", 18, android.R.color.white));
        message.setGravity(Gravity.CENTER);
        message.setShadowLayer(8, 0, 0, Color.BLACK);
        FrameLayout.LayoutParams top = new FrameLayout.LayoutParams(-1, -2, Gravity.TOP);
        top.topMargin = Ui.dp(this, 24);
        root.addView(message, top);

        LinearLayout bar = new LinearLayout(this);
        add(bar, Ui.button(this, "Close", false, this::finish));
        add(bar, Ui.button(this, "Photo", true, this::shutter));
        add(bar, Ui.button(this, "Flip", false, this::flip));
        FrameLayout.LayoutParams bottom = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        int m = Ui.dp(this, 12);
        bottom.setMargins(m, m, m, m);
        root.addView(bar, bottom);
        root.setFitsSystemWindows(true);
        setContentView(root);

        orientation = new OrientationEventListener(this) {
            @Override public void onOrientationChanged(int degrees) {
                if (degrees != ORIENTATION_UNKNOWN) deviceDegrees = (degrees + 45) / 90 * 90 % 360;
            }
        };
    }

    private void add(LinearLayout bar, View v) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
        int m = Ui.dp(this, 6);
        lp.setMargins(m, 0, m, 0);
        bar.addView(v, lp);
    }

    // Start/stop rather than resume/pause: an earbud tap briefly pauses this screen.
    @Override protected void onStart() {
        super.onStart();
        started = true;
        visible = this;
        orientation.enable();
        if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) openCamera();
        else requestPermissions(new String[] {Manifest.permission.CAMERA}, 1);
    }

    @Override protected void onStop() {
        started = false;
        if (visible == this) visible = null;
        orientation.disable();
        closeCamera();
        super.onStop();
    }

    @Override public void onRequestPermissionsResult(int code, String[] names, int[] results) {
        if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) openCamera();
        else message.setText("Allow camera access to take photos");
    }

    /** Called by the earbuds and the on-screen button. */
    String shutter() {
        if (session == null) return "camera not ready";
        if (countdown > 0) return "countdown already running";
        countdown = Prefs.cameraDelay(this);
        if (countdown == 0) capture();
        else tick();
        return "camera shutter";
    }

    private void tick() {
        if (countdown == 0) {
            capture();
            return;
        }
        message.setText(String.valueOf(countdown));
        message.setTextSize(64);
        main.postDelayed(() -> {
            if (countdown == 0) return; // closed meanwhile
            countdown--;
            tick();
        }, 1000);
    }

    private void flip() {
        front = !front;
        closeCamera();
        openCamera();
    }

    @SuppressLint("MissingPermission")
    private void openCamera() {
        if (!started || opening || camera != null || !preview.isAvailable()
                || checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) return;
        CameraManager manager = getSystemService(CameraManager.class);
        try {
            String id = find(manager);
            if (id == null) {
                show("No camera found");
                return;
            }
            info = manager.getCameraCharacteristics(id);
            opening = true;
            boolean wantedFront = front;
            manager.openCamera(id, new CameraDevice.StateCallback() {
                @Override public void onOpened(CameraDevice device) {
                    opening = false;
                    if (!started || wantedFront != front) {
                        device.close();
                        openCamera(); // reopens with the current lens, if still showing
                        return;
                    }
                    camera = device;
                    startPreview();
                }
                @Override public void onDisconnected(CameraDevice device) { fail(device, "Camera is in use"); }
                @Override public void onError(CameraDevice device, int error) { fail(device, "Camera error " + error); }
                private void fail(CameraDevice device, String why) {
                    opening = false;
                    device.close();
                    if (camera == device) closeCamera();
                    show(why);
                }
            }, main);
        } catch (CameraAccessException | SecurityException | IllegalArgumentException e) {
            opening = false;
            show("Cannot open camera");
        }
    }

    private String find(CameraManager manager) throws CameraAccessException {
        int want = front ? CameraCharacteristics.LENS_FACING_FRONT : CameraCharacteristics.LENS_FACING_BACK;
        for (String id : manager.getCameraIdList()) {
            Integer facing = manager.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING);
            if (facing != null && facing == want) return id;
        }
        return null;
    }

    private void startPreview() {
        try {
            StreamConfigurationMap map = info.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
            Size view = largest(map.getOutputSizes(SurfaceTexture.class), 1920);
            Size photo = largest(map.getOutputSizes(ImageFormat.JPEG), Integer.MAX_VALUE);
            SurfaceTexture texture = preview.getSurfaceTexture();
            texture.setDefaultBufferSize(view.getWidth(), view.getHeight());
            surface = new Surface(texture);
            int width = preview.getWidth();
            preview.getLayoutParams().height = width * view.getWidth() / view.getHeight();
            preview.requestLayout();
            reader = ImageReader.newInstance(photo.getWidth(), photo.getHeight(), ImageFormat.JPEG, 2);
            reader.setOnImageAvailableListener(this::onPhoto, main);
            camera.createCaptureSession(new SessionConfiguration(SessionConfiguration.SESSION_REGULAR,
                    Arrays.asList(new OutputConfiguration(surface), new OutputConfiguration(reader.getSurface())),
                    getMainExecutor(), new CameraCaptureSession.StateCallback() {
                @Override public void onConfigured(CameraCaptureSession s) {
                    if (camera != s.getDevice()) return;
                    try {
                        CaptureRequest.Builder b = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
                        b.addTarget(surface);
                        b.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE);
                        s.setRepeatingRequest(b.build(), null, main);
                        session = s;
                        show("Tap your earbuds to take a photo");
                    } catch (CameraAccessException | IllegalStateException e) {
                        show("Cannot start camera");
                    }
                }
                @Override public void onConfigureFailed(CameraCaptureSession s) { show("Cannot start camera"); }
            }));
        } catch (CameraAccessException | RuntimeException e) {
            closeCamera();
            show("Cannot start camera");
        }
    }

    /** Biggest 4:3 size no wider than the limit, or failing that the biggest of any shape. */
    private static Size largest(Size[] sizes, int maxWidth) {
        Size best = null, any = sizes[0];
        for (Size s : sizes) {
            if (s.getWidth() > maxWidth) continue;
            if (any.getWidth() > maxWidth || area(s) > area(any)) any = s;
            if (s.getWidth() * 3 == s.getHeight() * 4 && (best == null || area(s) > area(best))) best = s;
        }
        return best != null ? best : any;
    }

    private static long area(Size s) { return (long) s.getWidth() * s.getHeight(); }

    private void capture() {
        if (session == null) return;
        try {
            CaptureRequest.Builder b = camera.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE);
            b.addTarget(reader.getSurface());
            b.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE);
            Integer sensor = info.get(CameraCharacteristics.SENSOR_ORIENTATION);
            int turn = front ? -deviceDegrees : deviceDegrees;
            b.set(CaptureRequest.JPEG_ORIENTATION, ((sensor == null ? 90 : sensor) + turn + 360) % 360);
            b.set(CaptureRequest.JPEG_QUALITY, (byte) 95);
            session.capture(b.build(), null, main);
            show("Saving…");
        } catch (CameraAccessException | IllegalStateException e) {
            show("Photo failed");
        }
    }

    private void onPhoto(ImageReader source) {
        byte[] bytes;
        try (Image image = source.acquireNextImage()) {
            if (image == null) return;
            ByteBuffer buffer = image.getPlanes()[0].getBuffer();
            bytes = new byte[buffer.remaining()];
            buffer.get(bytes);
        }
        new Thread(() -> {
            boolean saved = save(bytes);
            main.post(() -> show(saved ? "Saved to Gallery, TapShade album" : "Could not save photo"));
        }).start();
    }

    private boolean save(byte[] jpeg) {
        ContentValues values = new ContentValues();
        values.put(MediaStore.Images.Media.DISPLAY_NAME, "TapShade_" + System.currentTimeMillis() + ".jpg");
        values.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
        values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_DCIM + "/TapShade");
        values.put(MediaStore.Images.Media.IS_PENDING, 1);
        Uri uri = null;
        try {
            uri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
            if (uri == null) return false;
            try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                out.write(jpeg);
            }
            ContentValues done = new ContentValues();
            done.put(MediaStore.Images.Media.IS_PENDING, 0);
            getContentResolver().update(uri, done, null, null);
            return true;
        } catch (IOException | RuntimeException e) {
            if (uri != null) getContentResolver().delete(uri, null, null);
            return false;
        }
    }

    private void closeCamera() {
        countdown = 0;
        session = null;
        if (camera != null) camera.close();
        camera = null;
        if (reader != null) reader.close();
        reader = null;
        if (surface != null) surface.release();
        surface = null;
    }

    private void show(String text) {
        message.setTextSize(18);
        message.setText(text);
    }

    @Override public void onSurfaceTextureAvailable(SurfaceTexture s, int w, int h) { openCamera(); }
    @Override public void onSurfaceTextureSizeChanged(SurfaceTexture s, int w, int h) {}
    @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture s) { closeCamera(); return true; }
    @Override public void onSurfaceTextureUpdated(SurfaceTexture s) {}
}

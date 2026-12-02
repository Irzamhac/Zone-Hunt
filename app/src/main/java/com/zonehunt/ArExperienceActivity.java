package com.zonehunt;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.opengl.GLES11Ext;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.ar.core.Anchor;
import com.google.ar.core.ArCoreApk;
import com.google.ar.core.Config;
import com.google.ar.core.Frame;
import com.google.ar.core.HitResult;
import com.google.ar.core.Plane;
import com.google.ar.core.Session;
import com.google.ar.core.Trackable;
import com.google.ar.core.exceptions.CameraNotAvailableException;
import com.google.ar.core.exceptions.NotYetAvailableException;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.objects.DetectedObject;
import com.google.mlkit.vision.objects.ObjectDetection;
import com.google.mlkit.vision.objects.ObjectDetector;
import com.google.mlkit.vision.objects.defaults.ObjectDetectorOptions;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/**
 * ARCore plane placement + ML Kit live object detection.
 * The detector uses ML Kit's built-in coarse categories; it does not identify arbitrary named objects.
 */
public class ArExperienceActivity extends Activity implements GLSurfaceView.Renderer {
    private static final int CAMERA_REQUEST = 771;
    private GLSurfaceView surface;
    private volatile Session session;
    private boolean installRequested = false;
    private volatile boolean sessionReady = false;
    private TextView status;
    private TextView detectionText;
    private DetectionOverlayView detectionOverlay;
    private ObjectDetector detector;
    private final AtomicBoolean detectionBusy = new AtomicBoolean(false);
    private int frameCounter = 0;
    private final ArrayList<Anchor> lootAnchors = new ArrayList<>();
    private final float[] viewMatrix = new float[16];
    private final float[] projectionMatrix = new float[16];
    private int cameraProgram, cubeProgram, cameraTexture;\n    private boolean cameraTextureConfigured = false;\n    private int displayRotation = android.view.Surface.ROTATION_0;
    private int cameraPosition, cameraUv, cameraSampler;
    private int cubePosition, cubeMvp, cubeColor;
    private FloatBuffer quadVertices, quadUvs, cubeVertices;
    private volatile float tapX = -1, tapY = -1;
    private int viewWidth = 1, viewHeight = 1;
    private final float[] modelMatrix = new float[16];
    private final float[] mvpMatrix = new float[16];
    private final float[] scaleMatrix = new float[16];

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION |
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);

        ObjectDetectorOptions options = new ObjectDetectorOptions.Builder()
                .setDetectorMode(ObjectDetectorOptions.STREAM_MODE)
                .enableMultipleObjects()
                .enableClassification()
                .build();
        detector = ObjectDetection.getClient(options);

        FrameLayout root = new FrameLayout(this);
        surface = new GLSurfaceView(this);
        surface.setEGLContextClientVersion(2);
        surface.setPreserveEGLContextOnPause(true);
        surface.setRenderer(this);
        surface.setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);
        root.addView(surface, new FrameLayout.LayoutParams(-1, -1));
        detectionOverlay = new DetectionOverlayView(this);
        root.addView(detectionOverlay, new FrameLayout.LayoutParams(-1, -1));

        status = new TextView(this);
        status.setTextColor(Color.WHITE);
        status.setTextSize(14);
        status.setPadding(18, 14, 18, 14);
        status.setBackgroundColor(0xAA101820);
        status.setText("ARCore: finding surfaces. Move the phone slowly.");
        FrameLayout.LayoutParams sp = new FrameLayout.LayoutParams(-1, -2);
        sp.topMargin = 12;
        root.addView(status, sp);

        detectionText = new TextView(this);
        detectionText.setTextColor(Color.WHITE);
        detectionText.setTextSize(12);
        detectionText.setPadding(14, 10, 14, 10);
        detectionText.setBackgroundColor(0xAA101820);
        detectionText.setText("Object recognition: starting");
        FrameLayout.LayoutParams dp = new FrameLayout.LayoutParams(-1, -2);
        dp.gravity = android.view.Gravity.BOTTOM;
        root.addView(detectionText, dp);
        setContentView(root);

        surface.setOnTouchListener((v, event) -> {
            if (event.getAction() == MotionEvent.ACTION_UP) {
                tapX = event.getX();
                tapY = event.getY();
                surface.requestRender();
                return true;
            }
            return true;
        });

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.CAMERA}, CAMERA_REQUEST);
        }
    }

    private void createSession() throws Exception {
        if (session != null) return;
        ArCoreApk.InstallStatus install = ArCoreApk.getInstance().requestInstall(this, !installRequested);
        if (install == ArCoreApk.InstallStatus.INSTALL_REQUESTED) {
            installRequested = true;
            runOnUiThread(() -> status.setText("Installing Google Play Services for AR. Return here after installation."));
            return;
        }
        session = new Session(this);
        Config config = new Config(session);
        config.setPlaneFindingMode(Config.PlaneFindingMode.HORIZONTAL_AND_VERTICAL);
        config.setFocusMode(Config.FocusMode.AUTO);
        session.configure(config);
        sessionReady = true;
    }

    @Override protected void onResume() {
        super.onResume();
        if (surface != null) surface.onResume();
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) return;
        try {
            createSession();
            if (session != null) session.resume();
        } catch (Exception e) {
            sessionReady = false;
            final String reason = e.getClass().getSimpleName() + ": " + String.valueOf(e.getMessage());
            runOnUiThread(() -> { status.setText("AR is not available on this device. The normal GPS game remains available. " + reason); detectionText.setText("Object recognition needs the AR camera session on this build."); });
            Toast.makeText(this, "ARCore unavailable on this device.", Toast.LENGTH_LONG).show();
        }
    }

    @Override protected void onPause() {
        if (session != null) session.pause();
        if (surface != null) surface.onPause();
        super.onPause();
    }

    @Override protected void onDestroy() {
        if (session != null) { session.close(); session = null; }
        if (detector != null) detector.close();
        for (Anchor a : lootAnchors) a.detach();
        lootAnchors.clear();
        super.onDestroy();
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == CAMERA_REQUEST && results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) {
            recreate();
        } else if (requestCode == CAMERA_REQUEST) {
            Toast.makeText(this, "Camera permission is required for AR.", Toast.LENGTH_LONG).show();
            finish();
        }
    }

    @Override public void onSurfaceCreated(GL10 gl, EGLConfig config) {
        cameraTextureConfigured = false;
        cameraProgram = linkProgram(
                "attribute vec4 a_Position; attribute vec2 a_TexCoord; varying vec2 v_TexCoord; void main(){gl_Position=a_Position;v_TexCoord=a_TexCoord;}",
                "#extension GL_OES_EGL_image_external : require\nprecision mediump float; uniform samplerExternalOES sTexture; varying vec2 v_TexCoord; void main(){gl_FragColor=texture2D(sTexture,v_TexCoord);}");
        cubeProgram = linkProgram(
                "attribute vec4 a_Position; uniform mat4 u_MVP; void main(){gl_Position=u_MVP*a_Position;}",
                "precision mediump float; uniform vec4 u_Color; void main(){gl_FragColor=u_Color;}");
        cameraPosition = GLES20.glGetAttribLocation(cameraProgram, "a_Position");
        cameraUv = GLES20.glGetAttribLocation(cameraProgram, "a_TexCoord");
        cameraSampler = GLES20.glGetUniformLocation(cameraProgram, "sTexture");
        cubePosition = GLES20.glGetAttribLocation(cubeProgram, "a_Position");
        cubeMvp = GLES20.glGetUniformLocation(cubeProgram, "u_MVP");
        cubeColor = GLES20.glGetUniformLocation(cubeProgram, "u_Color");

        float[] quad = {-1,-1, 1,-1, -1,1, 1,1};
        float[] uv = {0,0, 1,0, 0,1, 1,1};
        quadVertices = buffer(quad);
        quadUvs = buffer(uv);
        cubeVertices = buffer(new float[]{
                -0.5f,-0.5f,-0.5f, 0.5f,-0.5f,-0.5f, 0.5f,0.5f,-0.5f, -0.5f,-0.5f,-0.5f, 0.5f,0.5f,-0.5f, -0.5f,0.5f,-0.5f,
                -0.5f,-0.5f,0.5f, 0.5f,0.5f,0.5f, 0.5f,-0.5f,0.5f, -0.5f,-0.5f,0.5f, -0.5f,0.5f,0.5f, 0.5f,0.5f,0.5f,
                -0.5f,-0.5f,-0.5f, -0.5f,0.5f,-0.5f, -0.5f,0.5f,0.5f, -0.5f,-0.5f,-0.5f, -0.5f,0.5f,0.5f, -0.5f,-0.5f,0.5f,
                0.5f,-0.5f,-0.5f, 0.5f,-0.5f,0.5f, 0.5f,0.5f,0.5f, 0.5f,-0.5f,-0.5f, 0.5f,0.5f,0.5f, 0.5f,0.5f,-0.5f,
                -0.5f,0.5f,-0.5f, 0.5f,0.5f,-0.5f, 0.5f,0.5f,0.5f, -0.5f,0.5f,-0.5f, 0.5f,0.5f,0.5f, -0.5f,0.5f,0.5f,
                -0.5f,-0.5f,-0.5f, -0.5f,-0.5f,0.5f, 0.5f,-0.5f,0.5f, -0.5f,-0.5f,-0.5f, 0.5f,-0.5f,0.5f, 0.5f,-0.5f,-0.5f
        });
        int[] textures = new int[1];
        GLES20.glGenTextures(1, textures, 0);
        cameraTexture = textures[0];
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, cameraTexture);
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR);
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
        if (session != null) { session.setCameraTextureName(cameraTexture); cameraTextureConfigured = true; }
        GLES20.glEnable(GLES20.GL_DEPTH_TEST);
    }

    @Override public void onSurfaceChanged(GL10 gl, int width, int height) {
        viewWidth = Math.max(1, width);
        viewHeight = Math.max(1, height);
        GLES20.glViewport(0, 0, width, height);
        displayRotation = getWindowManager().getDefaultDisplay().getRotation();\n        if (session != null) session.setDisplayGeometry(displayRotation, width, height);
    }

    @Override public void onDrawFrame(GL10 gl) {
        if (session == null || !sessionReady) {
            GLES20.glClearColor(0.03f,0.05f,0.08f,1f);
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
            return;
        }
        try {
            if (!cameraTextureConfigured) { session.setCameraTextureName(cameraTexture); cameraTextureConfigured = true; }\n            session.setDisplayGeometry(displayRotation, viewWidth, viewHeight);\n            Frame frame = session.update();
            frame.getCamera().getViewMatrix(viewMatrix, 0);
            frame.getCamera().getProjectionMatrix(projectionMatrix, 0, 0.1f, 100f);
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
            drawCameraBackground(frame);
            processTap(frame);
            if (++frameCounter % 12 == 0) detectObjects(frame);
            for (int i = lootAnchors.size()-1; i >= 0; i--) {
                Anchor anchor = lootAnchors.get(i);
                if (anchor.getTrackingState() == com.google.ar.core.TrackingState.STOPPED) {
                    anchor.detach();
                    lootAnchors.remove(i);
                } else if (anchor.getTrackingState() == com.google.ar.core.TrackingState.TRACKING) {
                    float[] pose = new float[16];
                    anchor.getPose().toMatrix(pose, 0);
                    Matrix.setIdentityM(scaleMatrix, 0);
                    Matrix.scaleM(scaleMatrix, 0, 0.12f, 0.12f, 0.12f);
                    Matrix.multiplyMM(modelMatrix, 0, pose, 0, scaleMatrix, 0);
                    Matrix.multiplyMM(mvpMatrix, 0, viewMatrix, 0, modelMatrix, 0);
                    Matrix.multiplyMM(mvpMatrix, 0, projectionMatrix, 0, mvpMatrix, 0);
                    drawCube(mvpMatrix);
                }
            }
            Plane plane = firstTrackingPlane();
            final String message = plane == null
                    ? "Move slowly to detect a floor or ground surface."
                    : "Surface detected. Tap a surface to place a loot crate. Placed: " + lootAnchors.size();
            runOnUiThread(() -> status.setText(message));
        } catch (CameraNotAvailableException e) {
            runOnUiThread(() -> status.setText("Camera unavailable. Close other camera apps and reopen AR."));
        } catch (Exception ignored) { }
    }

    private Plane firstTrackingPlane() {
        for (Plane p : session.getAllTrackables(Plane.class)) {
            if (p.getTrackingState() == com.google.ar.core.TrackingState.TRACKING &&
                    p.getSubsumedBy() == null) return p;
        }
        return null;
    }

    private void processTap(Frame frame) {
        float x = tapX, y = tapY;
        if (x < 0 || y < 0) return;
        tapX = tapY = -1;
        for (HitResult hit : frame.hitTest(x, y)) {
            Trackable trackable = hit.getTrackable();
            if (trackable instanceof Plane && ((Plane) trackable).isPoseInPolygon(hit.getHitPose())) {
                lootAnchors.add(hit.createAnchor());
                runOnUiThread(() -> status.setText("Loot crate placed. Tap another detected surface to place more."));
                break;
            }
        }
    }

    private void detectObjects(Frame frame) {
        if (!detectionBusy.compareAndSet(false, true)) return;
        android.media.Image image = null;
        try {
            image = frame.acquireCameraImage();
            final int sourceWidth = image.getWidth();
            final int sourceHeight = image.getHeight();
            InputImage input = InputImage.fromMediaImage(image, 0);
            android.media.Image owned = image;
            detector.process(input)
                    .addOnSuccessListener(objects -> {
                        detectionOverlay.setDetections(objects, sourceWidth, sourceHeight);
                        StringBuilder labels = new StringBuilder("Objects: ");
                        if (objects.isEmpty()) labels.append("none recognized");
                        for (DetectedObject object : objects) {
                            if (!object.getLabels().isEmpty()) {
                                labels.append(object.getLabels().get(0).getText()).append("  ");
                            } else {
                                labels.append("object  ");
                            }
                        }
                        final String result = labels.toString();
                        runOnUiThread(() -> detectionText.setText(result));
                    })
                    .addOnFailureListener(e -> runOnUiThread(() -> detectionText.setText("Object recognition unavailable: " + e.getMessage())))
                    .addOnCompleteListener(task -> {
                        owned.close();
                        detectionBusy.set(false);
                    });
        } catch (NotYetAvailableException e) {
            detectionBusy.set(false);
        } catch (Exception e) {
            if (image != null) image.close();
            detectionBusy.set(false);
        }
    }


    private static class DetectionOverlayView extends View {
        private final Paint boxPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private List<DetectedObject> detections = new ArrayList<>();
        private int sourceWidth = 1, sourceHeight = 1;

        DetectionOverlayView(Activity context) {
            super(context);
            setWillNotDraw(false);
            boxPaint.setColor(Color.rgb(80, 255, 170));
            boxPaint.setStyle(Paint.Style.STROKE);
            boxPaint.setStrokeWidth(4f);
            labelPaint.setColor(Color.WHITE);
            labelPaint.setTextSize(30f);
            labelPaint.setShadowLayer(4f, 1f, 1f, Color.BLACK);
        }

        void setDetections(List<DetectedObject> objects, int width, int height) {
            detections = new ArrayList<>(objects);
            sourceWidth = Math.max(1, width);
            sourceHeight = Math.max(1, height);
            postInvalidate();
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (detections.isEmpty()) return;
            float scale = Math.max(getWidth() / (float) sourceWidth, getHeight() / (float) sourceHeight);
            float offsetX = (getWidth() - sourceWidth * scale) * 0.5f;
            float offsetY = (getHeight() - sourceHeight * scale) * 0.5f;
            for (DetectedObject object : detections) {
                Rect b = object.getBoundingBox();
                RectF box = new RectF(offsetX + b.left * scale, offsetY + b.top * scale,
                        offsetX + b.right * scale, offsetY + b.bottom * scale);
                canvas.drawRect(box, boxPaint);
                String label = object.getLabels().isEmpty() ? "Object" : object.getLabels().get(0).getText();
                canvas.drawText(label, box.left, Math.max(32f, box.top - 8f), labelPaint);
            }
        }
    }

    private void drawCameraBackground(Frame frame) {
        FloatBuffer ndc = buffer(new float[]{-1,-1, 1,-1, -1,1, 1,1});
        FloatBuffer uv = ByteBuffer.allocateDirect(8 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        frame.transformCoordinates2d(
                com.google.ar.core.Coordinates2d.OPENGL_NORMALIZED_DEVICE_COORDINATES,
                ndc,
                com.google.ar.core.Coordinates2d.TEXTURE_NORMALIZED, uv);
        uv.position(0);
        GLES20.glDisable(GLES20.GL_DEPTH_TEST);
        GLES20.glUseProgram(cameraProgram);
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, cameraTexture);
        GLES20.glUniform1i(cameraSampler, 0);
        GLES20.glEnableVertexAttribArray(cameraPosition);
        GLES20.glVertexAttribPointer(cameraPosition, 2, GLES20.GL_FLOAT, false, 0, quadVertices);
        GLES20.glEnableVertexAttribArray(cameraUv);
        GLES20.glVertexAttribPointer(cameraUv, 2, GLES20.GL_FLOAT, false, 0, uv);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);
        GLES20.glDisableVertexAttribArray(cameraPosition);
        GLES20.glDisableVertexAttribArray(cameraUv);
        GLES20.glEnable(GLES20.GL_DEPTH_TEST);
    }

    private void drawCube(float[] mvp) {
        GLES20.glUseProgram(cubeProgram);
        GLES20.glUniformMatrix4fv(cubeMvp, 1, false, mvp, 0);
        GLES20.glUniform4f(cubeColor, 0.78f, 0.56f, 0.22f, 1f);
        GLES20.glEnableVertexAttribArray(cubePosition);
        GLES20.glVertexAttribPointer(cubePosition, 3, GLES20.GL_FLOAT, false, 0, cubeVertices);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 36);
        GLES20.glDisableVertexAttribArray(cubePosition);
    }

    private int linkProgram(String vertex, String fragment) {
        int vs = compile(GLES20.GL_VERTEX_SHADER, vertex);
        int fs = compile(GLES20.GL_FRAGMENT_SHADER, fragment);
        int program = GLES20.glCreateProgram();
        GLES20.glAttachShader(program, vs);
        GLES20.glAttachShader(program, fs);
        GLES20.glLinkProgram(program);
        int[] ok = new int[1];
        GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, ok, 0);
        if (ok[0] == 0) throw new RuntimeException(GLES20.glGetProgramInfoLog(program));
        return program;
    }

    private int compile(int type, String source) {
        int shader = GLES20.glCreateShader(type);
        GLES20.glShaderSource(shader, source);
        GLES20.glCompileShader(shader);
        int[] ok = new int[1];
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, ok, 0);
        if (ok[0] == 0) throw new RuntimeException(GLES20.glGetShaderInfoLog(shader));
        return shader;
    }

    private FloatBuffer buffer(float[] values) {
        FloatBuffer b = ByteBuffer.allocateDirect(values.length * 4)
                .order(ByteOrder.nativeOrder()).asFloatBuffer();
        b.put(values).position(0);
        return b;
    }
}
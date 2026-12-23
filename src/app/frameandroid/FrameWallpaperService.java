package app.frameandroid;

import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ImageDecoder;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.drawable.AnimatedImageDrawable;
import android.graphics.drawable.Drawable;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.service.wallpaper.WallpaperService;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.View;
import android.webkit.WebSettings;
import android.webkit.WebView;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

public class FrameWallpaperService extends WallpaperService {
    @Override
    public Engine onCreateEngine() {
        return new FrameEngine();
    }

    private final class FrameEngine extends Engine
            implements SharedPreferences.OnSharedPreferenceChangeListener {
        private final Handler handler = new Handler(Looper.getMainLooper());
        private final LiquidRenderer liquid = new LiquidRenderer();
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final long startTime = System.currentTimeMillis();

        private SharedPreferences prefs;
        private boolean visible;
        private int width;
        private int height;
        private float offsetX = 0.5f;
        private float rippleX = -1;
        private float rippleY = -1;
        private long rippleStart = -1;

        private MediaPlayer player;
        private boolean playerPrepared;
        private Bitmap bitmap;
        private Drawable animatedDrawable;
        private WebView webView;
        private String loadedKey = "";

        private final Runnable frame = new Runnable() {
            @Override
            public void run() {
                if (!visible) return;
                String mode = mode();
                if (!Prefs.MODE_VIDEO.equals(mode)) drawFrame();
                handler.postDelayed(this, frameDelay());
            }
        };

        @Override
        public void onCreate(SurfaceHolder surfaceHolder) {
            super.onCreate(surfaceHolder);
            setTouchEventsEnabled(true);
            prefs = Prefs.get(FrameWallpaperService.this);
            prefs.registerOnSharedPreferenceChangeListener(this);
        }

        @Override
        public void onDestroy() {
            stopAll();
            if (prefs != null) prefs.unregisterOnSharedPreferenceChangeListener(this);
            super.onDestroy();
        }

        @Override
        public void onSurfaceCreated(SurfaceHolder holder) {
            super.onSurfaceCreated(holder);
            reload(true);
        }

        @Override
        public void onSurfaceChanged(SurfaceHolder holder, int format, int w, int h) {
            super.onSurfaceChanged(holder, format, w, h);
            width = w;
            height = h;
            if (webView != null) layoutWebView();
            if (player != null && holder.getSurface().isValid()) {
                try { player.setSurface(holder.getSurface()); } catch (Exception ignored) {}
            }
            if (visible) drawFrame();
        }

        @Override
        public void onSurfaceDestroyed(SurfaceHolder holder) {
            handler.removeCallbacks(frame);
            releasePlayer();
            super.onSurfaceDestroyed(holder);
        }

        @Override
        public void onVisibilityChanged(boolean isVisible) {
            visible = isVisible;
            handler.removeCallbacks(frame);
            if (visible) {
                reload(false);
                if (player != null && playerPrepared) {
                    try { player.start(); } catch (Exception ignored) {}
                }
                if (animatedDrawable instanceof AnimatedImageDrawable) {
                    ((AnimatedImageDrawable) animatedDrawable).start();
                }
                if (webView != null) {
                    webView.onResume();
                    webView.resumeTimers();
                }
                handler.post(frame);
            } else {
                if (player != null && playerPrepared) {
                    try { player.pause(); } catch (Exception ignored) {}
                }
                if (animatedDrawable instanceof AnimatedImageDrawable) {
                    ((AnimatedImageDrawable) animatedDrawable).stop();
                }
                if (webView != null) {
                    webView.onPause();
                    webView.pauseTimers();
                }
            }
        }

        @Override
        public void onOffsetsChanged(float xOffset, float yOffset, float xOffsetStep,
                                     float yOffsetStep, int xPixelOffset, int yPixelOffset) {
            offsetX = xOffset;
            if (visible && Prefs.MODE_LIQUID.equals(mode())) drawFrame();
        }

        @Override
        public void onTouchEvent(MotionEvent event) {
            if (event.getAction() == MotionEvent.ACTION_DOWN
                    || event.getAction() == MotionEvent.ACTION_MOVE) {
                rippleX = event.getX();
                rippleY = event.getY();
                rippleStart = System.currentTimeMillis();
                if (webView != null) {
                    MotionEvent copy = MotionEvent.obtain(event);
                    webView.dispatchTouchEvent(copy);
                    copy.recycle();
                }
                if (visible && Prefs.MODE_LIQUID.equals(mode())) drawFrame();
            }
            super.onTouchEvent(event);
        }

        @Override
        public void onSharedPreferenceChanged(SharedPreferences sharedPreferences, String key) {
            if (Prefs.MODE.equals(key) || Prefs.URI.equals(key) || Prefs.URL.equals(key)
                    || Prefs.SOUND.equals(key)) {
                handler.post(() -> {
                    reload(true);
                    if (visible) {
                        handler.removeCallbacks(frame);
                        handler.post(frame);
                    }
                });
            }
        }

        private String mode() {
            return prefs.getString(Prefs.MODE, Prefs.MODE_LIQUID);
        }

        private long frameDelay() {
            return prefs.getBoolean(Prefs.FPS60, false) ? 16L : 33L;
        }

        private void reload(boolean force) {
            String key = mode() + "|" + prefs.getString(Prefs.URI, "")
                    + "|" + prefs.getString(Prefs.URL, "")
                    + "|" + prefs.getBoolean(Prefs.SOUND, false);
            if (!force && key.equals(loadedKey)) return;
            loadedKey = key;
            stopMedia();
            try {
                switch (mode()) {
                    case Prefs.MODE_VIDEO:
                        loadVideo();
                        break;
                    case Prefs.MODE_IMAGE:
                        loadImage();
                        break;
                    case Prefs.MODE_WEB:
                        loadWeb(prefs.getString(Prefs.URL, ""), null);
                        break;
                    case Prefs.MODE_HTML:
                        loadWeb(null, readHtml());
                        break;
                    default:
                        break;
                }
            } catch (Exception e) {
                // Fall back to the built-in liquid wallpaper instead of a black screen.
                stopMedia();
                prefs.edit().putString(Prefs.MODE, Prefs.MODE_LIQUID).apply();
            }
            if (visible) drawFrame();
        }

        private Uri selectedUri() {
            String value = prefs.getString(Prefs.URI, "");
            return value == null || value.isEmpty() ? null : Uri.parse(value);
        }

        private void loadVideo() throws Exception {
            Uri uri = selectedUri();
            if (uri == null) throw new IllegalStateException("No video selected");
            player = new MediaPlayer();
            playerPrepared = false;
            player.setDataSource(FrameWallpaperService.this, uri);
            player.setLooping(true);
            float volume = prefs.getBoolean(Prefs.SOUND, false) ? 1f : 0f;
            player.setVolume(volume, volume);
            try {
                player.setVideoScalingMode(
                        MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING);
            } catch (Exception ignored) {}
            SurfaceHolder holder = getSurfaceHolder();
            if (holder.getSurface() != null && holder.getSurface().isValid()) {
                player.setSurface(holder.getSurface());
            }
            player.setOnPreparedListener(mp -> {
                playerPrepared = true;
                if (visible) {
                    try { mp.start(); } catch (Exception ignored) {}
                }
            });
            player.setOnErrorListener((mp, what, extra) -> {
                handler.post(() -> {
                    stopMedia();
                    prefs.edit().putString(Prefs.MODE, Prefs.MODE_LIQUID).apply();
                    if (visible) drawFrame();
                });
                return true;
            });
            player.prepareAsync();
        }

        private void loadImage() throws Exception {
            Uri uri = selectedUri();
            if (uri == null) throw new IllegalStateException("No image selected");
            String type = getContentResolver().getType(uri);
            boolean animatedType = type != null
                    && (type.contains("gif") || type.contains("webp"));
            if (animatedType) {
                ImageDecoder.Source source = ImageDecoder.createSource(getContentResolver(), uri);
                animatedDrawable = ImageDecoder.decodeDrawable(source);
                if (animatedDrawable instanceof AnimatedImageDrawable) {
                    ((AnimatedImageDrawable) animatedDrawable).setRepeatCount(
                            AnimatedImageDrawable.REPEAT_INFINITE);
                    if (visible) ((AnimatedImageDrawable) animatedDrawable).start();
                }
                return;
            }
            try (InputStream input = getContentResolver().openInputStream(uri)) {
                if (input == null) throw new IllegalStateException("Cannot open image");
                bitmap = BitmapFactory.decodeStream(input);
            }
            if (bitmap == null) throw new IllegalStateException("Cannot decode image");
        }

        private String readHtml() throws Exception {
            Uri uri = selectedUri();
            if (uri == null) throw new IllegalStateException("No HTML selected");
            try (InputStream input = getContentResolver().openInputStream(uri);
                 ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                if (input == null) throw new IllegalStateException("Cannot open HTML");
                byte[] buffer = new byte[8192];
                int read;
                while ((read = input.read(buffer)) != -1) output.write(buffer, 0, read);
                return output.toString(StandardCharsets.UTF_8.name());
            }
        }

        private void loadWeb(String url, String html) {
            webView = new WebView(FrameWallpaperService.this);
            webView.setLayerType(View.LAYER_TYPE_SOFTWARE, null);
            webView.setBackgroundColor(Color.rgb(5, 13, 32));
            WebSettings settings = webView.getSettings();
            settings.setJavaScriptEnabled(true);
            settings.setDomStorageEnabled(true);
            settings.setMediaPlaybackRequiresUserGesture(false);
            settings.setLoadWithOverviewMode(true);
            settings.setUseWideViewPort(true);
            layoutWebView();
            if (html != null) {
                webView.loadDataWithBaseURL("about:blank", html,
                        "text/html", "UTF-8", null);
            } else if (url != null && !url.isEmpty()) {
                webView.loadUrl(url);
            } else {
                throw new IllegalStateException("No web URL");
            }
            if (!visible) {
                webView.onPause();
                webView.pauseTimers();
            }
        }

        private void layoutWebView() {
            if (webView == null) return;
            int w = width > 0 ? width : getResources().getDisplayMetrics().widthPixels;
            int h = height > 0 ? height : getResources().getDisplayMetrics().heightPixels;
            webView.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
            webView.layout(0, 0, w, h);
        }

        private void drawFrame() {
            SurfaceHolder holder = getSurfaceHolder();
            if (holder == null || width <= 0 || height <= 0) return;
            Canvas canvas = null;
            try {
                canvas = holder.lockCanvas();
                if (canvas == null) return;
                canvas.drawColor(Color.rgb(5, 13, 32));
                switch (mode()) {
                    case Prefs.MODE_IMAGE:
                        drawImage(canvas);
                        break;
                    case Prefs.MODE_WEB:
                    case Prefs.MODE_HTML:
                        if (webView != null) {
                            layoutWebView();
                            webView.draw(canvas);
                        } else {
                            drawLiquid(canvas);
                        }
                        break;
                    case Prefs.MODE_VIDEO:
                        // MediaPlayer draws directly to the surface.
                        break;
                    default:
                        drawLiquid(canvas);
                        break;
                }
            } catch (Exception ignored) {
            } finally {
                if (canvas != null) {
                    try { holder.unlockCanvasAndPost(canvas); } catch (Exception ignored) {}
                }
            }
        }

        private void drawLiquid(Canvas canvas) {
            float rippleAge = rippleStart < 0 ? -1f
                    : (System.currentTimeMillis() - rippleStart) / 900f;
            liquid.draw(canvas, width, height, System.currentTimeMillis() - startTime,
                    offsetX, rippleX, rippleY, rippleAge);
        }

        private void drawImage(Canvas canvas) {
            if (animatedDrawable != null) {
                int dw = animatedDrawable.getIntrinsicWidth();
                int dh = animatedDrawable.getIntrinsicHeight();
                if (dw <= 0 || dh <= 0) {
                    animatedDrawable.setBounds(0, 0, width, height);
                } else {
                    Rect dest = centerCropRect(dw, dh);
                    animatedDrawable.setBounds(dest);
                }
                animatedDrawable.draw(canvas);
                return;
            }
            if (bitmap != null && !bitmap.isRecycled()) {
                Rect src = centerCropSource(bitmap.getWidth(), bitmap.getHeight());
                canvas.drawBitmap(bitmap, src, new Rect(0, 0, width, height), paint);
                return;
            }
            drawLiquid(canvas);
        }

        private Rect centerCropRect(int sourceW, int sourceH) {
            float scale = Math.max(width / (float) sourceW, height / (float) sourceH);
            int w = Math.round(sourceW * scale);
            int h = Math.round(sourceH * scale);
            int left = (width - w) / 2;
            int top = (height - h) / 2;
            return new Rect(left, top, left + w, top + h);
        }

        private Rect centerCropSource(int sourceW, int sourceH) {
            float screenRatio = width / (float) height;
            float sourceRatio = sourceW / (float) sourceH;
            if (sourceRatio > screenRatio) {
                int cropW = Math.round(sourceH * screenRatio);
                int left = (sourceW - cropW) / 2;
                return new Rect(left, 0, left + cropW, sourceH);
            } else {
                int cropH = Math.round(sourceW / screenRatio);
                int top = (sourceH - cropH) / 2;
                return new Rect(0, top, sourceW, top + cropH);
            }
        }

        private void stopMedia() {
            releasePlayer();
            if (animatedDrawable instanceof AnimatedImageDrawable) {
                ((AnimatedImageDrawable) animatedDrawable).stop();
            }
            animatedDrawable = null;
            if (bitmap != null && !bitmap.isRecycled()) bitmap.recycle();
            bitmap = null;
            if (webView != null) {
                webView.stopLoading();
                webView.destroy();
                webView = null;
            }
        }

        private void releasePlayer() {
            if (player != null) {
                try { player.stop(); } catch (Exception ignored) {}
                try { player.release(); } catch (Exception ignored) {}
                player = null;
                playerPrepared = false;
            }
        }

        private void stopAll() {
            handler.removeCallbacks(frame);
            stopMedia();
        }
    }
}

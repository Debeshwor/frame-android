package app.frameandroid;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.WallpaperManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private static final int PICK_VIDEO = 101;
    private static final int PICK_IMAGE = 102;
    private static final int PICK_HTML = 103;

    private TextView status;
    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = Prefs.get(this);
        setContentView(buildUi());
        refreshStatus();
    }

    private View buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(28), dp(20), dp(28));
        root.setBackground(gradient(Color.rgb(5, 13, 32), Color.rgb(7, 42, 54), dp(0)));
        scroll.addView(root, new ScrollView.LayoutParams(-1, -2));

        TextView title = text("Frame Android", 34, Color.WHITE, true);
        root.addView(title);
        TextView sub = text("Unofficial Android build inspired by Frame Rust\nVideo • Web/HTML • Image/GIF • Liquid", 15,
                Color.rgb(174, 214, 230), false);
        sub.setPadding(0, dp(6), 0, dp(18));
        root.addView(sub);

        LiquidPreview preview = new LiquidPreview(this);
        LinearLayout.LayoutParams previewLp = new LinearLayout.LayoutParams(-1, dp(210));
        previewLp.bottomMargin = dp(16);
        root.addView(preview, previewLp);

        status = text("", 15, Color.rgb(226, 248, 255), false);
        status.setPadding(dp(16), dp(14), dp(16), dp(14));
        status.setBackground(gradient(Color.argb(190, 13, 42, 68), Color.argb(190, 10, 66, 76), dp(22)));
        LinearLayout.LayoutParams statusLp = new LinearLayout.LayoutParams(-1, -2);
        statusLp.bottomMargin = dp(16);
        root.addView(status, statusLp);

        root.addView(section("Choose wallpaper"));
        root.addView(actionButton("Liquid Aqua  —  built-in", v -> {
            saveMode(Prefs.MODE_LIQUID, null, "Liquid Aqua");
            toast("Liquid Aqua selected");
        }));
        root.addView(actionButton("Choose video  —  MP4 / WebM / MKV", v -> pick(PICK_VIDEO, "video/*")));
        root.addView(actionButton("Choose image or GIF", v -> pick(PICK_IMAGE, "image/*")));
        root.addView(actionButton("Choose HTML file", v -> pick(PICK_HTML, "text/html")));
        root.addView(actionButton("Enter web URL", v -> askUrl()));

        root.addView(section("Settings"));
        root.addView(switchRow("Video sound", Prefs.SOUND, false));
        root.addView(switchRow("60 FPS liquid / web  (more battery)", Prefs.FPS60, false));

        Button set = new Button(this);
        set.setText("Set as live wallpaper");
        set.setTextSize(18);
        set.setTypeface(Typeface.DEFAULT_BOLD);
        set.setTextColor(Color.rgb(4, 24, 30));
        set.setAllCaps(false);
        set.setBackground(gradient(Color.rgb(183, 243, 74), Color.rgb(45, 212, 191), dp(26)));
        set.setOnClickListener(v -> setWallpaper());
        LinearLayout.LayoutParams setLp = new LinearLayout.LayoutParams(-1, dp(62));
        setLp.topMargin = dp(22);
        root.addView(set, setLp);

        TextView note = text("v0.1 test build. It pauses when the wallpaper is not visible.\n\n"
                        + "Not in this build yet: Wallpaper Engine .pkg scenes, Live2D models, "
                        + "Steam Workshop and Windows .exe apps. Those Windows parts need a separate Android renderer — they cannot be converted directly.",
                14, Color.rgb(157, 190, 205), false);
        note.setPadding(dp(4), dp(18), dp(4), 0);
        root.addView(note);
        return scroll;
    }

    private TextView section(String value) {
        TextView view = text(value, 17, Color.WHITE, true);
        view.setPadding(dp(2), dp(10), 0, dp(10));
        return view;
    }

    private Button actionButton(String label, View.OnClickListener listener) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextSize(16);
        button.setTextColor(Color.WHITE);
        button.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        button.setPadding(dp(18), 0, dp(18), 0);
        button.setAllCaps(false);
        button.setBackground(gradient(Color.argb(205, 18, 54, 82), Color.argb(205, 12, 74, 84), dp(22)));
        button.setOnClickListener(listener);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(58));
        lp.bottomMargin = dp(10);
        button.setLayoutParams(lp);
        return button;
    }

    private View switchRow(String label, String key, boolean fallback) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(8), dp(12), dp(8));
        row.setBackground(gradient(Color.argb(170, 13, 42, 68), Color.argb(170, 10, 58, 70), dp(20)));
        TextView text = text(label, 15, Color.WHITE, false);
        row.addView(text, new LinearLayout.LayoutParams(0, -2, 1f));
        Switch toggle = new Switch(this);
        toggle.setChecked(prefs.getBoolean(key, fallback));
        toggle.setOnCheckedChangeListener((buttonView, isChecked) ->
                prefs.edit().putBoolean(key, isChecked).apply());
        row.addView(toggle);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(56));
        lp.bottomMargin = dp(10);
        row.setLayoutParams(lp);
        return row;
    }

    private TextView text(String value, int sp, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(sp);
        view.setTextColor(color);
        view.setLineSpacing(0, 1.12f);
        if (bold) view.setTypeface(Typeface.DEFAULT_BOLD);
        return view;
    }

    private GradientDrawable gradient(int start, int end, int radius) {
        GradientDrawable drawable = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR, new int[]{start, end});
        drawable.setCornerRadius(radius);
        drawable.setStroke(dp(1), Color.argb(70, 190, 240, 255));
        return drawable;
    }

    private void pick(int request, String type) {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType(type);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        startActivityForResult(intent, request);
    }

    private void askUrl() {
        EditText input = new EditText(this);
        input.setHint("https://example.com/wallpaper.html");
        input.setText(prefs.getString(Prefs.URL, ""));
        input.setSingleLine(true);
        new AlertDialog.Builder(this)
                .setTitle("Web wallpaper URL")
                .setView(input)
                .setPositiveButton("Use URL", (dialog, which) -> {
                    String url = input.getText().toString().trim();
                    if (url.isEmpty()) return;
                    if (!url.startsWith("http://") && !url.startsWith("https://")) {
                        url = "https://" + url;
                    }
                    prefs.edit().putString(Prefs.URL, url).apply();
                    saveMode(Prefs.MODE_WEB, null, url);
                    toast("Web wallpaper selected");
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        try {
            getContentResolver().takePersistableUriPermission(uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (SecurityException ignored) {
            // Some providers do not offer persistable access; the URI may still work.
        }
        String label = displayName(uri);
        if (requestCode == PICK_VIDEO) saveMode(Prefs.MODE_VIDEO, uri, label);
        else if (requestCode == PICK_IMAGE) saveMode(Prefs.MODE_IMAGE, uri, label);
        else if (requestCode == PICK_HTML) saveMode(Prefs.MODE_HTML, uri, label);
        toast("Selected: " + label);
    }

    private void saveMode(String mode, Uri uri, String label) {
        SharedPreferences.Editor editor = prefs.edit()
                .putString(Prefs.MODE, mode)
                .putString(Prefs.LABEL, label);
        if (uri != null) editor.putString(Prefs.URI, uri.toString());
        editor.apply();
        refreshStatus();
    }

    private void refreshStatus() {
        if (status == null) return;
        String mode = prefs.getString(Prefs.MODE, Prefs.MODE_LIQUID);
        String label = prefs.getString(Prefs.LABEL, "Liquid Aqua");
        String modeName;
        switch (mode) {
            case Prefs.MODE_VIDEO: modeName = "Video"; break;
            case Prefs.MODE_IMAGE: modeName = "Image / GIF"; break;
            case Prefs.MODE_WEB: modeName = "Web"; break;
            case Prefs.MODE_HTML: modeName = "HTML file"; break;
            default: modeName = "Liquid Aqua"; break;
        }
        status.setText("Selected: " + modeName + "\n" + label);
    }

    private String displayName(Uri uri) {
        try (Cursor cursor = getContentResolver().query(uri,
                new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                String name = cursor.getString(0);
                if (name != null && !name.isEmpty()) return name;
            }
        } catch (Exception ignored) {
        }
        String segment = uri.getLastPathSegment();
        return segment == null ? uri.toString() : segment;
    }

    private void setWallpaper() {
        ComponentName component = new ComponentName(this, FrameWallpaperService.class);
        Intent intent = new Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER);
        intent.putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, component);
        try {
            startActivity(intent);
        } catch (Exception e) {
            try {
                startActivity(new Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER));
            } catch (Exception ignored) {
                toast("Open Settings → Wallpaper → Live wallpapers → Frame Android");
            }
        }
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private static final class LiquidPreview extends View {
        private final LiquidRenderer renderer = new LiquidRenderer();
        private final long start = System.currentTimeMillis();

        LiquidPreview(Activity activity) {
            super(activity);
            setBackgroundColor(Color.TRANSPARENT);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int save = canvas.save();
            android.graphics.Path clip = new android.graphics.Path();
            float radius = 24f * getResources().getDisplayMetrics().density;
            clip.addRoundRect(0, 0, getWidth(), getHeight(), radius, radius,
                    android.graphics.Path.Direction.CW);
            canvas.clipPath(clip);
            renderer.draw(canvas, getWidth(), getHeight(),
                    System.currentTimeMillis() - start, 0.5f, -1, -1, -1);
            canvas.restoreToCount(save);
            postInvalidateDelayed(33);
        }
    }
}

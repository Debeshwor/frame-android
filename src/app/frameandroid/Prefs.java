package app.frameandroid;

import android.content.Context;
import android.content.SharedPreferences;

final class Prefs {
    static final String NAME = "frame_android";
    static final String MODE = "mode";
    static final String URI = "uri";
    static final String LABEL = "label";
    static final String URL = "url";
    static final String SOUND = "sound";
    static final String FPS60 = "fps60";

    static final String MODE_LIQUID = "liquid";
    static final String MODE_VIDEO = "video";
    static final String MODE_IMAGE = "image";
    static final String MODE_WEB = "web";
    static final String MODE_HTML = "html";

    private Prefs() {}

    static SharedPreferences get(Context context) {
        return context.getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }
}

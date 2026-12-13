package com.example.tafsir;

import android.content.SharedPreferences;

class Theme {
    static final String[] NAMES = {"عادي", "ورقي دافئ", "أخضر مريح", "رمادي هادئ", "عنبري (ضوء أزرق أقل)", "ليلي", "ليلي أزرق", "ليلي بني", "أسود تام"};
    static final int FIRST_DARK = 5;
    // طبقة التلوين فوق الموقع
    static final String[] TINT = {"", "#f6ecd6", "#ddeedd", "#e6e6e3", "#ffe4bd", "", "#e1ebff", "#fff0e1", ""};
    // ألوان القارئ دون إنترنت: الخلفية ثم النص
    static final String[] BG = {"#fffdf8", "#f6ecd6", "#ddeedd", "#e6e6e3", "#ffe4bd", "#121514", "#1a2334", "#2a1d10", "#000000"};
    static final String[] FG = {"#1b1f1d", "#3b2f20", "#1f2d22", "#222222", "#33240f", "#e8ecea", "#d9e2f0", "#ecdcc4", "#cfcfcf"};

    static int get(SharedPreferences p) {
        int t = p.getInt("theme", p.getBoolean("night", false) ? FIRST_DARK : 0);
        return t >= 0 && t < NAMES.length ? t : 0;
    }

    static String script(int t) {
        String f = t < FIRST_DARK ? "" : t == 8 ? "invert(1) hue-rotate(180deg)" : "invert(0.92) hue-rotate(180deg)";
        return "(function(){var r=document.documentElement,d=document.getElementById('_th'),c='" + TINT[t] + "';r.style.filter='" + f + "';"
            + "if(!c){if(d)d.remove();return}if(!d){d=document.createElement('div');d.id='_th';r.appendChild(d)}"
            + "d.style.cssText='position:fixed;top:0;left:0;right:0;bottom:0;pointer-events:none;mix-blend-mode:multiply;z-index:2147483647;background:'+c})()";
    }
}

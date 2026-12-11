package com.akira.loader;

import android.content.Context;
import android.graphics.LinearGradient;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.widget.TextView;

/** Restrained gold sheen for contributor names. */
public class GoldNameView extends TextView {
    public GoldNameView(Context context) { super(context); }
    public GoldNameView(Context context, AttributeSet attrs) { super(context, attrs); }

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w > 0 && h > 0) {
            LinearGradient gold = new LinearGradient(0, 0, 0, h,
                new int[] {0xFFC49A45, 0xFFFFE7A0, 0xFFD0A64F},
                new float[] {0f, 0.48f, 1f}, Shader.TileMode.CLAMP);
            getPaint().setShader(gold);
            setShadowLayer(0.7f, 0f, 0.7f, 0x554B3717);
        }
    }
}

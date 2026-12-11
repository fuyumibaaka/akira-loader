package com.akira.loader;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.widget.ImageView;

/** Rounded image clipping that also works on older Android versions supported by AIDE projects. */
public class RoundedImageView extends ImageView {
    private float cornerRadius = 0f;
    private final Path clipPath = new Path();
    private final RectF bounds = new RectF();

    public RoundedImageView(Context context) { super(context); init(); }
    public RoundedImageView(Context context, AttributeSet attrs) { super(context, attrs); init(); }
    public RoundedImageView(Context context, AttributeSet attrs, int defStyle) { super(context, attrs, defStyle); init(); }

    private void init() { setScaleType(ScaleType.CENTER_CROP); }

    public void setCornerRadius(float radiusPx) {
        cornerRadius = radiusPx;
        invalidate();
    }

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        bounds.set(0, 0, w, h);
        clipPath.reset();
        clipPath.addRoundRect(bounds, cornerRadius, cornerRadius, Path.Direction.CW);
    }

    @Override protected void onDraw(Canvas canvas) {
        int save = canvas.save();
        canvas.clipPath(clipPath);
        super.onDraw(canvas);
        canvas.restoreToCount(save);
    }
}

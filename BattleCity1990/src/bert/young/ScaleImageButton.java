package bert.young;

import android.content.Context;
import android.graphics.Canvas;
import android.util.AttributeSet;
import android.widget.ImageButton;

/**
 * 按下时只缩放"绘制内容"的 ImageButton。
 *
 * 直接改 scaleX/scaleY 会连系统命中判定一起缩小（ViewGroup 判断触摸落在哪个子 View 时
 * 会应用该 View 的变换矩阵），所以这里改成在 onDraw 里 canvas.scale：
 * View 的布局尺寸和触摸区域始终保持 100%，只有画出来的图变小。
 */
public final class ScaleImageButton extends ImageButton {
    /** 按下时缩放到的比例 */
    private static final float PRESS_SCALE      = 0.88f;
    private static final long  PRESS_DURATION   = 60;
    private static final long  RELEASE_DURATION = 100;
    /** 动画步进间隔，约 60fps */
    private static final long  FRAME_INTERVAL   = 16;

    private float mScale     = 1.0f;
    private float mFromScale = 1.0f;
    private float mToScale   = 1.0f;
    private long  mStartTime;
    private long  mDuration;

    private final Runnable mStep = new Runnable() {
        @Override
        public void run() {
            final long elapsed = System.currentTimeMillis() - mStartTime;
            if (mDuration <= 0 || elapsed >= mDuration) {
                mScale = mToScale;
                invalidate();
                return;
            }

            final float ratio = (float) elapsed / mDuration;
            mScale = mFromScale + (mToScale - mFromScale) * ratio;
            invalidate();
            postDelayed(this, FRAME_INTERVAL);
        }
    };

    public ScaleImageButton(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    public void setPressed(boolean pressed) {
        super.setPressed(pressed);

        StartScale(pressed ? PRESS_SCALE : 1.0f,
                   pressed ? PRESS_DURATION : RELEASE_DURATION);
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(mStep);
        super.onDetachedFromWindow();
    }

    /** 从当前缩放值动画到目标值 */
    private void StartScale(float target, long duration) {
        removeCallbacks(mStep);

        if (mScale == target)
            return;

        mFromScale = mScale;
        mToScale   = target;
        mStartTime = System.currentTimeMillis();
        mDuration  = duration;

        post(mStep);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (mScale == 1.0f) {
            super.onDraw(canvas);
            return;
        }

        final int save = canvas.save();
        canvas.scale(mScale, mScale, getWidth() / 2f, getHeight() / 2f);
        super.onDraw(canvas);
        canvas.restoreToCount(save);
    }
}

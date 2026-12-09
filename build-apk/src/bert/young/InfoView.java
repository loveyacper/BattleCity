package bert.young;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.view.View;

class InfoView extends View {
    private  Paint   mPaint;
    
    private  Rect    mSrc  = new Rect();
    private  Rect    mDst  = new Rect();
    
    private static  View  smView = null;
    public  static  View  Instance() {
        return    smView;
    }
    
    public InfoView(Context context) {   
        super(context);
        
        smView = this;
    }

    public InfoView(Context context, AttributeSet attrs) {  
        super(context, attrs);
        smView = this;
        
        mPaint = new Paint();
        mPaint.setAntiAlias(true);
    } 

    public void onDraw(Canvas canvas) { 
        super.onDraw(canvas);
        canvas.drawColor(Color.BLACK);
        
        if (!GameWorld.Instance().IsPlaying()) 
            return;

        PlayerTank  me = GameWorld.Instance().GetMe();
        if (null == me)
            return;

        final int width  = getWidth()  - getPaddingLeft() - getPaddingRight();
        final int height = getHeight() - getPaddingTop()  - getPaddingBottom();
        if (width <= 0 || height <= 0)
            return;

        // 图标大小完全跟着面板大小走：10行敌人 + 3行生命 + 2行文字，共约17行
        final int cell = Math.min(width / 2, height / 17);
        if (cell <= 0)
            return;

        final int offsetX = getPaddingLeft() + (width  - 2 * cell) / 2;
        final int offsetY = getPaddingTop()  + (height - 17 * cell) / 2;
        
        final int lifeOffset  = 28 * MyResource.RawTankSize();
        // 生命图标在精灵图里只有 8x8（敌方图标是 16x16），不能按整格裁
        final int lifeIconRawSize = MyResource.RawTankSize() / 2;
        final int enemyOffset = 6 * MyResource.RawTankSize();
        final int enemyIconRawSize = MyResource.RawTankSize();
        
        mSrc.set(enemyOffset, 0,
                 enemyOffset + enemyIconRawSize, enemyIconRawSize);
        
        int  enemyCnt = 0;
        // 画敌人坦克数量
        for (int i = 0; i < 10; ++ i) {
            for (int j = 0; j < 2; ++ j) {
                if (enemyCnt  >= GameWorld.Instance().GetRemainEnemy())
                    break;
                
                ++ enemyCnt;

                mDst.set(offsetX + j * cell, offsetY + i * cell,
                         offsetX + j * cell + cell, offsetY + i * cell + cell);
                
                canvas.drawBitmap(MyResource.GetSpirit(), mSrc, mDst, mPaint);
            }
        }

        // 画己方生命数量
        mSrc.set(lifeOffset, 0,
                 lifeOffset + lifeIconRawSize, lifeIconRawSize);

        // 生命图标只有敌方图标的一半大小，按半格尺寸在格子中间绘制，才能和敌方图标的列对齐
        final int lifeSize = Math.max(1, cell / 2);
        final int lifePad  = (cell - lifeSize) / 2;

        int  lifeCnt = 0;
        for (int i = 0; i < 3; ++ i) {
            for (int j = 0; j < 2; ++ j) {

                if (lifeCnt  >= me.GetLife())
                    break;
                
                ++ lifeCnt;

                final int left = offsetX + j * cell + lifePad;
                final int top  = offsetY + (11 + i) * cell + lifePad;
                mDst.set(left, top, left + lifeSize, top + lifeSize);
                
                canvas.drawBitmap(MyResource.GetSpirit(), mSrc, mDst, mPaint);
            }
        }

        // 双打暂时不做分数
        if (BattleCity.smGameMode != GameMode.SINGLE)
            return;
        
        mPaint.setColor(Color.WHITE);
        mPaint.setTextSize(cell * 0.9f);
        mPaint.setTextAlign(Paint.Align.CENTER);
        
        final float centerX = offsetX + cell;
        canvas.drawText("分数", centerX, offsetY + 15 * cell, mPaint);
        canvas.drawText("" + me.mScore, centerX, offsetY + 16.8f * cell, mPaint);
    }
}

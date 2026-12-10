package bert.young;

import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

final class MyResource {
    /** 子弹图片 */
    private static Bitmap  mBulletBmp = null;   
    /** 带透明的精灵图片 */
    private static Bitmap  mSpiritBmp  = null;
    /** GAME OVER */
    private static Bitmap mOverBmp = null;
    /** PARTNER */
    private static Bitmap mPartner = null;
    /** END stage */
    private static Bitmap mEnd     = null;
    /** 资源初始化 */
    static  boolean Init(Resources  resource) {
        if (null == resource)
            return  false;

        // 这些是像素画，必须按图片原始分辨率解码：
        // decodeResource 默认会按屏幕密度做双线性放大（drawable 目录是 mdpi，2x/3x 屏会放大 2/3 倍），
        // 游戏再从这个"已经被插值过"的图里裁子图、缩放到格子大小，像素格子就对不齐了，
        // 表现是地形（尤其雪地的斜纹）出现脏边和拼接处的暗线。inScaled = false 可以避免这一步。
        final BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inScaled = false;

        mBulletBmp  = BitmapFactory.decodeResource(resource, R.drawable.bullet, opts);
        mSpiritBmp  = BitmapFactory.decodeResource(resource, R.drawable.spirit, opts);
        mOverBmp    = BitmapFactory.decodeResource(resource, R.drawable.gameover, opts);
        mPartner    = BitmapFactory.decodeResource(resource, R.drawable.partner, opts);
        mEnd        = BitmapFactory.decodeResource(resource, R.drawable.endstage, opts);

        if (null == mBulletBmp ||
            null == mSpiritBmp ||
            null == mOverBmp ||
            null == mPartner) {
            return false;
        }

        return  true;
    }

    static int RawTankSize() {
        return  mSpiritBmp.getHeight() / 2;
    }
    
    static final Bitmap GetBulletBmp() {
        return  mBulletBmp;
    }
    
    static final int RawBulletSize() {
        return  mBulletBmp.getHeight();
    }
    
    static final int RawExplodeSize() {
        return  mSpiritBmp.getHeight();
    }

    static final int RawBornSize() {
        return  mSpiritBmp.getHeight() / 2;
    }
    
    /** test only 不会用Android的assert，没法。。。*/
    static final int Assert(boolean condition , String str) {
        if (condition)
            return 0;

        System.out.println("BUG ASSERT : " + str);
        int a  = 5 / 0;
        return  a;
    }
    
    static final Bitmap GetSpirit() {
        return  mSpiritBmp;
    }
    
    static final Bitmap GetPartner() {
        return  mPartner;
    }
    
    static final Bitmap GetEndStage() {
        return  mEnd;
    }
    
    static final Bitmap GetOver() {
        return  mOverBmp;
    }
}

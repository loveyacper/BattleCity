package bert.young;

import android.graphics.Canvas;
import android.graphics.Rect;

enum  ObjectState {
    INVALID,
    MINSTATE,

    EXPLODE1,
    EXPLODE2,
    EXPLODE3,
    EXPLODE4,
    EXPLODE5,
 
    /** 生死分割线 */
    NORMAL,

    GOD,

    BORN1,
    BORN2,
    BORN3,
    BORN4,
    PROTECT1,
    PROTECT2,
    MAXSTATE;
    
    /** 该状态将参与碰撞检测、移动处理 */
    static boolean  IsAlive(ObjectState    state) {
        // 出生状态不参加碰撞，也不参加移动
        return  state == NORMAL ||
                state == PROTECT1 ||
                state == PROTECT2;
    }
    
    /** 该状态无敌 */
    static boolean   IsGod(ObjectState    state)   {
        return state.ordinal() > GOD.ordinal() &&
               state.ordinal() < MAXSTATE.ordinal();
    }
    
    /** 该状态将参与游戏逻辑 */
    static boolean   IsValid(ObjectState state) { 
        return state.ordinal() > MINSTATE.ordinal() &&
               state.ordinal() < MAXSTATE.ordinal();
    }
}


/** 这个类只考虑物体位置，身体尺寸，简单的矩形碰撞 */
abstract class GameObject {
    GameObject() {
        mState = ObjectState.INVALID;
    }
    
    enum ObjectType {
        PLAYER,
        ENEMY,
        BULLET,
        BONUS,
        HEAD,
    };
    
    abstract ObjectType  GetType();
    abstract int   GetBodySize();
    abstract void  Paint(Canvas canvas);
    abstract void  Update();
    
    static class Pos {
        int   x = 0;
        int   y = 0;
    }

    final Pos  GetPos() {
        return  mPos;
    }
    
    /** 设置位置，同时对齐渲染位置（用于出生、瞬移、网络同步等不连续移动） */
    final void  SetPos(int x, int y) {
        mPos.x = x;
        mPos.y = y;
        SyncRenderPos();
    }

    /** 逻辑移动专用：只改逻辑坐标，渲染时与上一帧位置做插值 */
    final void  SetMovePos(int x, int y) {
        mPos.x = x;
        mPos.y = y;
    }

    /** 每个逻辑帧开始时调用，记录上一逻辑帧的位置用于渲染插值 */
    final void  SnapshotPos() {
        SyncRenderPos();
    }

    /** 让渲染位置立刻与逻辑位置对齐，不产生插值过渡 */
    final void  SyncRenderPos() {
        mPrevPos.x = mPos.x;
        mPrevPos.y = mPos.y;
    }

    /** 设置渲染插值系数，(0, 1) 表示当前逻辑帧到下一逻辑帧之间的进度 */
    static void SetRenderAlpha(float alpha) {
        if (alpha < 0.0f)
            smRenderAlpha = 0.0f;
        else if (alpha > 1.0f)
            smRenderAlpha = 1.0f;
        else
            smRenderAlpha = alpha;
    }

    /** 渲染用 X 坐标：逻辑帧率只有18帧，插值后画面才够平滑 */
    final int  RenderX() {
        return  mPrevPos.x + Math.round((mPos.x - mPrevPos.x) * smRenderAlpha);
    }

    /** 渲染用 Y 坐标 */
    final int  RenderY() {
        return  mPrevPos.y + Math.round((mPos.y - mPrevPos.y) * smRenderAlpha);
    }

    final void SetState(ObjectState newState) {
        mStateChanged  = true;
        mState         = newState;
    }

    final ObjectState  GetState() {
        return   mState;
    }

    final Rect  GetBodyRect() {
        mBodyRect.left     = mPos.x;
        mBodyRect.top      = mPos.y;
        mBodyRect.right    = mBodyRect.left + GetBodySize();
        mBodyRect.bottom   = mBodyRect.top  + GetBodySize(); 
        
        return mBodyRect;
    }
    
    boolean     mStateChanged = false;
    Pos         mPos = new Pos();
    ObjectState mState;
    
    private final  Rect  mBodyRect   = new Rect();
    /** 上一逻辑帧的位置，绘制时与 mPos 插值 */
    private final  Pos   mPrevPos    = new Pos();
    /** 渲染插值系数，由游戏线程每帧设置 */
    private static float smRenderAlpha = 1.0f;
};

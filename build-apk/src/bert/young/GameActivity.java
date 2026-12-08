package bert.young;

import android.app.Activity;
import android.app.Service;
import android.content.Context;
import android.graphics.Point;
import android.graphics.Rect;
import android.media.AudioManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Vibrator;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.View.OnTouchListener;
import android.widget.LinearLayout;
import android.view.MotionEvent;
import bert.young.GameView.GameThread;
import bert.young.Movable.Dir;
import bert.young.UserAction.UserActionType;


// 声音资源
enum AudioID {
    AUDIO_OPENING,
    AUDIO_FIRE,
    AUDIO_HIT,
    AUDIO_BONUS,
    AUDIO_BLAST,
    AUDIO_OVER,
    AUDIO_LIFE,
    
    AUDIO_MAX,
}


final class Misc
{
    private static boolean    mVibrate;
    private static boolean    mMusic;
    private static int        mDefaultLife;
    private static int        mDefaultStage;

    private static Vibrator     mVibrator;
    private static AudioManager mAudioMgr;
    private static int[]    mSoundId = new int [AudioID.AUDIO_MAX.ordinal()];

    static boolean Init() {
        Activity  activity = GameActivity.Instance();
        activity.setVolumeControlStream(AudioManager.STREAM_MUSIC);

        mAudioMgr = (AudioManager)activity.getSystemService(Context.AUDIO_SERVICE);
        AudioPool.Create();
        mSoundId[0] = AudioPool.Load(activity, R.raw.opening);
        mSoundId[1] = AudioPool.Load(activity, R.raw.fire);
        mSoundId[2] = AudioPool.Load(activity, R.raw.hit);
        mSoundId[3] = AudioPool.Load(activity, R.raw.bonus);
        mSoundId[4] = AudioPool.Load(activity, R.raw.blast);
        mSoundId[5] = AudioPool.Load(activity, R.raw.gameover);
        mSoundId[6] = AudioPool.Load(activity, R.raw.bonus_life);
        
        mDefaultLife    = activity.getIntent().getIntExtra(BattleCity.KEY_LIFE, 3);
        mMusic          = activity.getIntent().getBooleanExtra(BattleCity.KEY_MUSIC, true);
        mVibrate        = activity.getIntent().getBooleanExtra(BattleCity.KEY_VIBRATE, true);
        mDefaultStage   = activity.getIntent().getIntExtra(BattleCity.KEY_STAGE, 1);
        mVibrator       = (Vibrator)activity.getSystemService(Service.VIBRATOR_SERVICE);

        return  true;
    }

    private static int GetCurVolume( ) {
        return  mAudioMgr.getStreamVolume(AudioManager.STREAM_MUSIC);
    }
    
    static void PlaySound(AudioID  id) {
        if (mMusic)
            AudioPool.Play(mSoundId[id.ordinal()], GetCurVolume(), 0);
    }
    
    static int GetDefaultStage() {
        return mDefaultStage;
    }
    
    static int GetDefaultLife() {
        return mDefaultLife;
    }

    static void Vibrate(long  ms) {
        if (mVibrate && null != mVibrator)
            mVibrator.vibrate(ms);
    }

    static void UnInit() {
        AudioPool.Destroy();
        for (int i = 0; i < mSoundId.length; ++ i) {
            mSoundId[i] = -1;
        }
    }
}


public class GameActivity extends Activity implements OnTouchListener {
    private static final String  TAG = "GameActivity";

    // 目前用不到，待以后存储游戏数据时使用
    //private GameThread m_thread = null; 

    public static GameActivity  Instance() {
        return  smGameAct;
    }
    private static  GameActivity   smGameAct;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        
        smGameAct = this;
        Misc.Init();
        
        // 全屏运行
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                WindowManager.LayoutParams.FLAG_FULLSCREEN);
        
        // 布局考虑：
        // 整个横屏：线性布局
        // 左侧 ： 表格布局——方向键
        // 中间 ： 游戏区——GameView
        // 右侧 ： 线性布局——三个按钮：子弹、暂停、退出
        LinearLayout   rootLayout = (LinearLayout)LayoutInflater.from(this).inflate(R.layout.game, null);
        if (null == rootLayout) {
            Log.e(TAG, "Can not find game layout");
            finish();
        }
    
        setContentView(rootLayout);
            
        DisplayMetrics metric = new DisplayMetrics();
        getWindowManager().getDefaultDisplay().getMetrics(metric);
        final int width  = metric.widthPixels;     // 屏幕宽度（像素）
        final int height = metric.heightPixels;    // 屏幕高度（像素）
        Log.d(TAG, "Screen width = "  + width);
        Log.d(TAG, "Screen height = " + height);
        //float density  = metric.density;      // 屏幕密度（0.75 / 1.0 / 1.5）
        //int densityDpi = metric.densityDpi;  // 屏幕密度DPI（120 / 160 / 240）
        
        // 游戏区尺寸由 GameView.onMeasure 自己算：取可用空间的短边，
        // 并保证是 2*IMAGE_NUM*8 的整数倍（STEP 需要能被4整除）。
        // 这里不再按屏幕高度写死大小，避免窄屏/宽屏下按钮被挤出屏幕。

        // 侧栏宽度：与 GameView.onMeasure 的算法保持一致（短边向下取整到 SIZE_UNIT 的倍数），
        // 剩余宽度左右平分
        final int sizeUnit  = 2 * Map.IMAGE_NUM * 8;
        final int available = Math.min(width, height);
        final int gameSize  = available < sizeUnit
                ? sizeUnit : available - available % sizeUnit;
        final int sideWidth = Math.max(0, (width - gameSize) / 2);

        // 方向键尽量做大：宽度铺满侧栏，高度不超过侧栏宽度，
        // 也不超过屏幕高度的 62%（给上面的 LOGO 留位置）
        final int padSize  = Math.min(sideWidth, (int) (height * 0.62f));
        // 开火键保持原来的大小
        final int fireSize = Math.min((int) (height * 0.38f), (int) (width * 0.26f));

        // 注册按钮事件    
        View padBtn = this.findViewById(R.id.pad);
        MyResource.Assert(null != padBtn, "Can not find pad button");
        
        SetControlSize(padBtn, padSize);
        padBtn.setOnTouchListener(this);
        padBtn.setFocusable(true);
        padBtn.setFocusableInTouchMode(true);      

        View fireBtn = this.findViewById(R.id.fire);
        MyResource.Assert(null != fireBtn, "Can not find fire button");

        SetControlSize(fireBtn, fireSize);
        fireBtn.setOnTouchListener(this);
        fireBtn.setFocusable(true);
        fireBtn.setFocusableInTouchMode(true);
    }

    /** 设置按钮的触摸区域高度，宽度跟随所在侧栏 */
    private static void SetControlSize(View view, int size) {
        ViewGroup.LayoutParams params = view.getLayoutParams();
        params.height = size;
        view.setLayoutParams(params);
    }

    /**
     * 更新按钮的按下态。开火键的按下图与常态图一样，所以额外做一个轻微缩放，
     * 让玩家能感知到"按下去了"。
     */
    private static void SetButtonPressed(View view, boolean pressed) {
        view.setPressed(pressed);

        if (R.id.fire != view.getId())
            return;

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.HONEYCOMB)
            return;

        final float scale = pressed ? 0.88f : 1.0f;
        view.animate().scaleX(scale).scaleY(scale)
                .setDuration(pressed ? 60 : 100).start();
    }

    @Override
    public  void onResume() {
        Log.d(TAG, "onResume");
        super.onResume();
        mInit = false;
    }
    
    @Override
    public  void onPause() {
        Log.d(TAG, "OnPause");
        mInit = false;
        TimerManager.Instance().KillAll();
        Misc.UnInit();
        GameWorld.Instance().ResetPlayer();
        super.onPause();
    }
    
    private boolean mInit       = false;
    private Rect    mPadRect    = new Rect();
    private Point   mPadCenter  = new Point();
    private Rect    mFireRect   = new Rect();
    private int  mMoveCnt;
    
    enum  ButtonType {
        NONE,
        UP,
        DOWN,
        LEFT,
        RIGHT,
        FIRE;
        
        static Dir Convert2Dir(ButtonType type) {
            switch (type) {
            case UP:      return Dir.UP;
            case DOWN:    return Dir.DOWN;
            case LEFT:    return Dir.LEFT;
            case RIGHT:   return Dir.RIGHT;
            default:      return Dir.NONE;
            }
        }
    };
    
    private ButtonType GetButton(float xx, float yy) {
        int x = (int)xx;
        int y = (int)yy;

        if (mPadRect.contains(x, y)) {
            final int  deltaX = x - mPadCenter.x;
            final int  deltaY = y - mPadCenter.y;
            
            final int absDeltaX = deltaX > 0 ? deltaX : -deltaX;
            final int absDeltaY = deltaY > 0 ? deltaY : -deltaY;
            
            if (absDeltaX > absDeltaY) {
                // 点落在水平轴附近
                if (deltaX > 0) {
                    return     ButtonType.RIGHT;
                } else {
                    return     ButtonType.LEFT;
                }
            } else {
                // 点落在竖直轴附近
                if (deltaY < 0) {
                    return     ButtonType.UP;
                } else {
                    return     ButtonType.DOWN;
                }
            }
        }
        
        if (mFireRect.contains(x, y)) {
            return  ButtonType.FIRE;
        }

        Misc.Vibrate(60);
        return  ButtonType.NONE;
    }

    /**
     * 把事件坐标换算成屏幕坐标后再判定按键。
     * 必须用"收到该事件的 View"自己的原点，不能共用一份偏移量：
     * 方向键和开火键是两个 View，同时按下时各自的坐标系不一样。
     */
    private ButtonType GetButtonAt(View view, MotionEvent event, int actionIndex) {
        final boolean isPad   = (R.id.pad == view.getId());
        final int     originX = isPad ? mPadRect.left : mFireRect.left;
        final int     originY = isPad ? mPadRect.top  : mFireRect.top;

        return  GetButton((int)event.getX(actionIndex) + originX,
                          (int)event.getY(actionIndex) + originY);
    }

    @Override
    public boolean onTouch(View view, MotionEvent event) {
        if (!mInit) {
            mInit = true;

            View   padBtn = this.findViewById(R.id.pad);
            if (!padBtn.getGlobalVisibleRect(mPadRect, new Point())) {
                Log.e(TAG, "Error get rect");
            }
            
            // 获取方向键中心点  圆心
            mPadCenter.x = mPadRect.left + (mPadRect.right - mPadRect.left) / 2;
            mPadCenter.y = mPadRect.top + (mPadRect.bottom - mPadRect.top) / 2;

            View  fBtn = this.findViewById(R.id.fire);
            fBtn.getGlobalVisibleRect(mFireRect, new Point());
        }

        final GameThread thread = GameView.Instance().GetThread();
        final PlayerTank  pMe = GameWorld.Instance().GetMe();
        if (null == thread || null == pMe || !pMe.IsControllable()) {
            return  true;
        }

        final int viewId = view.getId();
        final int action = event.getActionMasked() & MotionEvent.ACTION_MASK;
        switch (action) {
        case MotionEvent.ACTION_MOVE:
            // 10个MOVE消息处理一个
            if (++ mMoveCnt % 10 != 0) {
                return true;
            }
            break;
            
        case MotionEvent.ACTION_UP:
        case MotionEvent.ACTION_CANCEL:
            mMoveCnt = 0;
            break;
        }

        boolean   isHandled = true;
        final int actionIndex = event.getActionIndex();

        switch (action) {
        case MotionEvent.ACTION_UP:
        case MotionEvent.ACTION_CANCEL:
            // 只松开真正抬手的那个键；另一个键（比如一直按着的开火）保持按下状态
            SetButtonPressed(view, false);

            // 只有抬的是方向键才需要停下/滑行，否则松开开火键会把正在移动的坦克停住
            if (R.id.pad == viewId && pMe.mDir != Dir.NONE) {
                UserAction  act = new UserAction(UserActionType.ACTION_UP);
                thread.PushAction(act);
            }
            
            break;

        case MotionEvent.ACTION_MOVE:
            ButtonType  type = GetButtonAt(view, event, actionIndex);
            switch (type) {
            case UP:
            case DOWN:
            case LEFT:
            case RIGHT:
                UserAction  act = new UserAction(UserActionType.ACTION_MOVE);
                act.mValue = ButtonType.Convert2Dir(type).ordinal();
                thread.PushAction(act);
                break;
                
            case FIRE:
                act = new UserAction(UserActionType.ACTION_FIRE);
                thread.PushAction(act);
                break;

            default:    
                // 只有方向键的手指滑出按钮才表示"停下"；
                // 开火键的手指滑出开火区域不能把正在移动的坦克停住
                if (R.id.pad == viewId) {
                    pMe.SetDir(Dir.NONE);
                    if (BattleCity.smGameMode != GameMode.SINGLE) {
                        pMe.SendMoveMsg(Dir.NONE);    
                    }
                }
                break;
            }

            break;
            
        case MotionEvent.ACTION_DOWN:
            SetButtonPressed(view, true);
            
            switch (viewId) {
            case R.id.fire:
                UserAction  act = new UserAction(UserActionType.ACTION_FIRE);
                thread.PushAction(act);
                break;

            case R.id.pad:
                type = GetButtonAt(view, event, actionIndex);
                switch (type) {
                case UP:
                case DOWN:
                case LEFT:
                case RIGHT:
                    act = new UserAction(UserActionType.ACTION_MOVE);
                    act.mValue = ButtonType.Convert2Dir(type).ordinal();
                    thread.PushAction(act);
                    break;

                default:    
                    pMe.SetDir(Dir.NONE);
                    if (BattleCity.smGameMode != GameMode.SINGLE) {
                        pMe.SendMoveMsg(Dir.NONE);    
                    }
                    break;
                }
                
            default:
                break;
            }
            
            break;

        case MotionEvent.ACTION_POINTER_DOWN:   
            type = GetButtonAt(view, event, actionIndex);
            switch (type) {
            case UP:
            case DOWN:
            case LEFT:
            case RIGHT:
                SetButtonPressed(findViewById(R.id.pad), true);
                
                UserAction  act = new UserAction(UserActionType.ACTION_MOVE);
                act.mValue = ButtonType.Convert2Dir(type).ordinal();
                thread.PushAction(act);
                break;

            case FIRE:
                SetButtonPressed(findViewById(R.id.fire), true);
                act = new UserAction(UserActionType.ACTION_FIRE);
                thread.PushAction(act);
                break;

            default:        
                break;
            }
            break;
            
        case MotionEvent.ACTION_POINTER_UP:
            type = GetButtonAt(view, event, actionIndex);
            
            switch (type) {
            case UP:
            case DOWN:
            case LEFT:
            case RIGHT:
                SetButtonPressed(findViewById(R.id.pad), false);
                UserAction act = new UserAction(UserActionType.ACTION_UP2);
                thread.PushAction(act);
                break;

            case FIRE:
                SetButtonPressed(findViewById(R.id.fire), false);
                break;
            
            default:
                break;
            }
            break;
            
        default:
            break;
        }

        return  isHandled;
    }
    
    @Override
    public void onBackPressed() {
        mInit = false;
        TimerManager.Instance().KillAll();
        Misc.UnInit();
        GameWorld.Instance().ResetPlayer();
        this.finish();
    }
}

class  UserAction {
    enum UserActionType {
        ACTION_UP,
        ACTION_MOVE,
        ACTION_FIRE,
        ACTION_UP2,
    };
    
    UserAction(UserActionType type) {
        mType = type;
        mValue= 0;
    }
    
    UserActionType  mType;
    int             mValue;
}

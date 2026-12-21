package bert.young;

import java.util.Random;
import android.content.Context;
import android.os.Bundle;
import android.preference.PreferenceActivity;
import android.preference.PreferenceManager;

public class PrefActivity extends PreferenceActivity{

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        addPreferencesFromResource(R.xml.preference);
    }
     
    /** Get the current value of the music option */      
    public static boolean getMusic(Context context) {
        return PreferenceManager.getDefaultSharedPreferences(context)
        .getBoolean("music", true);
    }
    
    /** Get the current value of the vibrate option */      
    public static boolean getVibrate(Context context) {
        return PreferenceManager.getDefaultSharedPreferences(context)
        .getBoolean("vibrate", true);
    }
    
    /** Get the current value of the music option */      
    public static int getLife(Context context) {
        String lifeNum = PreferenceManager.getDefaultSharedPreferences(context)
        .getString("life", "3");

        return Integer.parseInt(lifeNum);
    }
    
    /** 偏好设置里"随机关卡"的 key */
    static final String KEY_RANDOM_STAGE = "randomstage";

    /** 偏好设置里"隐藏模式"的 key */
    static final String KEY_HIDDEN_MODE = "hiddenmode";

    /** 隐藏模式，默认关闭 */
    public static boolean getHiddenMode(Context context) {
        return PreferenceManager.getDefaultSharedPreferences(context)
        .getBoolean(KEY_HIDDEN_MODE, false);
    }

    private static final Random smRand = new Random();

    /**
     * 起始关卡：勾选了"随机关卡"就在 1 ~ 可进入的最大关卡之间随机，
     * 否则固定从第 1 关开始。
     */
    public static int getStage(Context context) {
        final boolean random = PreferenceManager.getDefaultSharedPreferences(context)
        .getBoolean(KEY_RANDOM_STAGE, false);

        if (random) {
            final int maxStage = getHiddenMode(context)
                    ? GameWorld.HIDDEN_MAX_STAGE : GameWorld.NORMAL_MAX_STAGE;
            return  1 + smRand.nextInt(maxStage);
        }

        return 1;
    }
}


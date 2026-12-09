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

    private static final Random smRand = new Random();

    /**
     * 起始关卡：勾选了"随机关卡"就在 1 ~ MAX_STAGE 之间随机，
     * 否则固定从第 1 关开始。
     */
    public static int getStage(Context context) {
        final boolean random = PreferenceManager.getDefaultSharedPreferences(context)
        .getBoolean(KEY_RANDOM_STAGE, false);

        if (random) {
            return  1 + smRand.nextInt(GameWorld.MAX_STAGE);
        }

        return 1;
    }
}


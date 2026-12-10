package io.tvosiptv;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Android's installer answers here: it asks the person to confirm, or says why it didn't install. */
public class UpdateReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent intent) {
        if (Updates.ACTION.equals(intent.getAction())) Updates.status(c, intent);
    }
}

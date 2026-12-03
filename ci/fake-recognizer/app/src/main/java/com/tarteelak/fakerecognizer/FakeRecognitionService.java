package com.tarteelak.fakerecognizer;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.RemoteException;
import android.speech.RecognitionService;
import android.speech.SpeechRecognizer;
import android.util.Log;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A stand-in recognition service for CI, where no real recogniser exists.
 *
 * The app under test is untouched: it binds to whatever the system names as its
 * recognition service, so this service is installed as its own APK and pointed
 * at with `settings put secure voice_recognition_service`. The app then receives
 * ordinary recognition callbacks and renders its own states.
 *
 * The script follows the recitation take played into the virtual microphone, so
 * the on-screen states and the audio track line up:
 *   turn 1  ayah 1, correct             (5.2 s)
 *   turn 2  ayah 2, correct             (6.3 s)
 *   turn 3  ayah 4 where ayah 3 is due: a wrong word (4.7 s)
 *   turn 4  ayah 3, the correction      (4.6 s)
 *   turn 5  ERROR_NETWORK: the app's silent session without a recogniser
 */
public class FakeRecognitionService extends RecognitionService {

    private static final String TAG = "FakeRecognizer";

    private static final class Turn {
        final String text;
        final long millis;
        final int error;

        Turn(String text, long millis, int error) {
            this.text = text;
            this.millis = millis;
            this.error = error;
        }
    }

    private final Turn[] script = new Turn[]{
            new Turn("\u0628\u0633\u0645 \u0627\u0644\u0644\u0647 \u0627\u0644\u0631\u062d\u0645\u0646 \u0627\u0644\u0631\u062d\u064a\u0645", 9000, 0),
            new Turn("\u0627\u0644\u062d\u0645\u062f \u0644\u0644\u0647 \u0631\u0628 \u0627\u0644\u0639\u0627\u0644\u0645\u064a\u0646", 9000, 0),
            // One wrong word where the first word of ayah 3 is expected, so the app
            // shows a single red word with the cursor waiting on it. The earlier
            // whole-ayah jump marked both words of ayah 3 missing at once.
            new Turn("\u0643\u062a\u0627\u0628", 14000, 0),
            new Turn("\u0627\u0644\u0631\u062d\u0645\u0646 \u0627\u0644\u0631\u062d\u064a\u0645", 9000, 0),
            new Turn("", 0, SpeechRecognizer.ERROR_NETWORK),
    };

    private final Handler handler = new Handler(Looper.getMainLooper());
    private Callback callback;
    private int turn = 0;

    @Override
    protected void onStartListening(Intent recognizerIntent, Callback listener) {
        callback = listener;
        try {
            listener.readyForSpeech(new Bundle());
            listener.beginningOfSpeech();
        } catch (RemoteException ignored) {
            return;
        }

        int index = Math.min(turn, script.length - 1);
        Turn current = script[index];
        turn = index + 1;
        Log.i(TAG, "turn=" + turn + " error=" + current.error + " text=" + current.text);

        if (current.error != 0) {
            final int code = current.error;
            handler.postDelayed(() -> {
                if (callback != listener) return;
                try {
                    listener.error(code);
                } catch (RemoteException ignored) {
                }
            }, 1500);
            return;
        }

        List<String> words = Arrays.asList(current.text.split(" "));
        for (int upTo = 1; upTo <= words.size(); upTo++) {
            final String partial = join(words, upTo);
            final long at = (current.millis * upTo) / (words.size() + 1);
            handler.postDelayed(() -> {
                if (callback != listener) return;
                try {
                    listener.partialResults(results(partial));
                } catch (RemoteException ignored) {
                }
            }, at);
        }
        handler.postDelayed(() -> {
            if (callback != listener) return;
            try {
                listener.endOfSpeech();
                listener.results(results(current.text));
            } catch (RemoteException ignored) {
            }
        }, current.millis);
    }

    private static String join(List<String> words, int upTo) {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < upTo; i++) {
            if (i > 0) builder.append(' ');
            builder.append(words.get(i));
        }
        return builder.toString();
    }

    private static Bundle results(String text) {
        ArrayList<String> list = new ArrayList<>();
        list.add(text);
        Bundle bundle = new Bundle();
        bundle.putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, list);
        return bundle;
    }

    @Override
    protected void onStopListening(Callback listener) {
        Log.i(TAG, "stop listening");
    }

    @Override
    protected void onCancel(Callback listener) {
        if (callback == listener) {
            callback = null;
        }
        Log.i(TAG, "cancelled");
    }
}

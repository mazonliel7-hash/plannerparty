
package com.example.liel;

import androidx.appcompat.app.AppCompatActivity;

import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.google.firebase.ai.FirebaseAI;
import com.google.firebase.ai.GenerativeModel;
import com.google.firebase.ai.java.GenerativeModelFutures;
import com.google.firebase.ai.type.Content;
import com.google.firebase.ai.type.GenerateContentResponse;
import com.google.firebase.ai.type.GenerativeBackend;
import com.google.firebase.ai.type.GenerationConfig;
import com.google.firebase.ai.type.Schema;

import com.google.firebase.appcheck.FirebaseAppCheck;
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory;

import com.google.common.util.concurrent.FutureCallback;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.common.util.concurrent.MoreExecutors;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.List;
import java.util.Map;

public class AssistantActivity extends AppCompatActivity {

    private LinearLayout messageContainer;
    private EditText messageInput;
    private Button sendButton;
    private Button backButton;
    private ScrollView chatScroll;

    private GenerativeModelFutures model;

    private final StringBuilder conversationHistory =
            new StringBuilder();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_assistant);

        messageContainer = findViewById(R.id.messageContainer);
        messageInput = findViewById(R.id.messageInput);
        sendButton = findViewById(R.id.sendButton);
        backButton = findViewById(R.id.backButton);
        chatScroll = findViewById(R.id.chatScroll);

        // כפתור חזרה
        backButton.setOnClickListener(v -> finish());

        // גם כפתור החזרה של המכשיר יפעל כרגיל

        appendMessage(
                "העוזרת",
                "היי! ✨ אני Party AI.\n\n" +
                        "אני כאן כדי לעזור לך לתכנן אירועים, " +
                        "לבחור רעיונות, לארגן משימות ולנהל תקציב.\n\n" +
                        "במה נתחיל?"
        );

        // חיבור Firebase AI
        try {

            FirebaseAppCheck.getInstance()
                    .installAppCheckProviderFactory(
                            DebugAppCheckProviderFactory.getInstance()
                    );

            Schema responseSchema = Schema.obj(
                    Map.of(
                            "answer", Schema.str(),
                            "suggestedTasks", Schema.array(Schema.str())
                    ),
                    List.of()
            );

            GenerationConfig.Builder configBuilder =
                    new GenerationConfig.Builder();

            configBuilder.responseMimeType = "application/json";
            configBuilder.responseSchema = responseSchema;

            GenerativeModel ai = FirebaseAI
                    .getInstance(GenerativeBackend.googleAI())
                    .generativeModel(
                            "gemini-4-hydrogen",
                            configBuilder.build()
                    );

            model = GenerativeModelFutures.from(ai);

        } catch (Exception e) {

            appendMessage(
                    "העוזרת",
                    "לא הצלחתי להתחבר לשירות AI. " +
                            "בדקי את הגדרות Firebase."
            );
        }

        sendButton.setOnClickListener(v -> sendMessage());

        messageInput.setOnEditorActionListener(
                (v, actionId, event) -> {

                    if (actionId == EditorInfo.IME_ACTION_SEND) {
                        sendMessage();
                        return true;
                    }

                    return false;
                }
        );
    }

    // שליחת הודעה
    private void sendMessage() {

        String userText = messageInput.getText()
                .toString()
                .trim();

        if (userText.isEmpty()) {
            return;
        }

        if (model == null) {
            appendMessage(
                    "העוזרת",
                    "החיבור ל-AI עדיין לא מוכן. בדקי את Firebase."
            );
            return;
        }

        appendMessage("את", userText);

        conversationHistory
                .append("משתמשת: ")
                .append(userText)
                .append("\n");

        messageInput.setText("");
        sendButton.setEnabled(false);
        sendButton.setText("...");

        String prompt =
                "את עוזרת חכמה באפליקציית Party Planner. " +
                        "את עוזרת לתכנן מסיבות ואירועים, לבחור רעיונות, " +
                        "לארגן משימות, אורחים, תקציב, אוכל וקישוטים. " +
                        "עני תמיד בעברית בצורה ידידותית, ברורה ומעשית. " +
                        "אם המשתמשת שואלת משהו שאינו קשור למסיבות, " +
                        "אפשר לענות גם עליו בצורה כללית. " +
                        "אל תמציאי מידע על נתוני האפליקציה שאין לך גישה אליהם. " +
                        "השתמשי בהיסטוריית השיחה כדי להבין את ההקשר. " +
                        "החזירי תשובה לפי הסכמה: answer הוא טקסט בעברית, " +
                        "ו-suggestedTasks היא רשימת משימות קצרות ורלוונטיות. " +
                        "אם אין משימות להציע, החזירי רשימה ריקה.\n\n" +
                        "היסטוריית השיחה:\n" +
                        conversationHistory +
                        "\nהעוזרת:";

        Content content = new Content.Builder()
                .addText(prompt)
                .build();

        ListenableFuture<GenerateContentResponse> response =
                model.generateContent(content);

        Futures.addCallback(
                response,
                new FutureCallback<GenerateContentResponse>() {

                    @Override
                    public void onSuccess(GenerateContentResponse result) {

                        String answer =
                                parseAssistantResponse(result.getText());

                        conversationHistory
                                .append("עוזרת: ")
                                .append(answer)
                                .append("\n");

                        runOnUiThread(() -> {

                            appendMessage("העוזרת", answer);

                            sendButton.setEnabled(true);
addOnUserLeaveHintListener();                            sendButton.setText("שליחה");
                        });
                    }
זה י
                    @Override
                    public void onFailure(Throwable t) {

                        runOnUiThread(() -> {

                            appendMessage(
                                    "העוזרת",
                                    "לא הצלחתי לקבל תשובה כרגע. " +
                                            "בדקי את חיבור האינטרנט ואת הגדרות Firebase."
                            );

                            sendButton.setEnabled(true);
                            sendButton.setText("שליחה");
                        });
                    }
                },
                MoreExecutors.directExecutor()
        );
    }

    // עיבוד תשובת ה-AI
    private String parseAssistantResponse(String responseText) {

        if (responseText == null || responseText.trim().isEmpty()) {
            return "לא קיבלתי תשובה. נסי לשאול שוב.";
        }

        try {

            JSONObject response = new JSONObject(responseText);

            String answer = response.optString("answer", "").trim();

            JSONArray tasks = response.optJSONArray("suggestedTasks");

            if (answer.isEmpty()) {
                answer = "הנה כמה רעיונות לתכנון המסיבה:";
            }

            StringBuilder formatted = new StringBuilder(answer);

            if (tasks != null && tasks.length() > 0) {

                formatted.append("\n\nמשימות שכדאי לשקול:");

                for (int i = 0; i < tasks.length(); i++) {

                    String task = tasks.optString(i, "").trim();

                    if (!task.isEmpty()) {
                        formatted.append("\n• ").append(task);
                    }
                }
            }

            return formatted.toString();

        } catch (JSONException e) {

            return "לא הצלחתי לקרוא את התשובה. נסי שוב.";
        }
    }

    // יצירת בועת הודעה
    private void appendMessage(String sender, String message) {

        boolean isUser = sender.equals("את");

        LinearLayout messageLayout = new LinearLayout(this);
        messageLayout.setOrientation(LinearLayout.VERTICAL);

        LinearLayout.LayoutParams messageParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        messageParams.gravity = isUser ? Gravity.END : Gravity.START;
        messageParams.setMargins(0, 0, 0, dp(14));

        TextView senderView = new TextView(this);
        senderView.setText(isUser ? "את" : "✦ Party AI");
        senderView.setTextSize(12);
        senderView.setTextColor(Color.rgb(160, 100, 125));
        senderView.setPadding(dp(5), dp(2), dp(5), dp(5));

        TextView messageView = new TextView(this);
        messageView.setText(message);
        messageView.setTextSize(16);
        messageView.setTextColor(Color.rgb(55, 45, 50));
        messageView.setTextDirection(View.TEXT_DIRECTION_RTL);
        messageView.setGravity(Gravity.RIGHT);
        messageView.setMaxWidth(dp(290));
        messageView.setPadding(dp(15), dp(12), dp(15), dp(12));

        GradientDrawable bubble = new GradientDrawable();

        if (isUser) {
            bubble.setColor(Color.rgb(252, 225, 235));
        } else {
            bubble.setColor(Color.WHITE);
        }

        bubble.setCornerRadius(dp(18));
        messageView.setBackground(bubble);

        messageLayout.addView(senderView);
        messageLayout.addView(messageView);

        messageContainer.addView(messageLayout, messageParams);

        chatScroll.post(() ->
                chatScroll.fullScroll(View.FOCUS_DOWN)
        );
    }

    private int dp(int value) {
        return (int) (value * getResources()
                .getDisplayMetrics().density + 0.5f);
    }
}

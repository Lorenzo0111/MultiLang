package me.lorenzo0111.multilang.realtime;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import okhttp3.Request;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * DeepL API translator. Free keys (ending with ":fx") use the free endpoint automatically.
 *
 * @see <a href="https://developers.deepl.com/docs/api-reference/translate">DeepL API reference</a>
 */
public class DeepLTranslator extends HttpTranslator {
    private final String apiKey;
    private final String endpoint;

    public DeepLTranslator(@NotNull String apiKey) {
        super("DeepL");
        this.apiKey = apiKey.trim();
        this.endpoint = this.apiKey.endsWith(":fx")
                ? "https://api-free.deepl.com/v2/translate"
                : "https://api.deepl.com/v2/translate";
    }

    @Override
    protected @Nullable String request(@NotNull String text, @NotNull String language) throws Exception {
        if (apiKey.isEmpty()) {
            throw new TranslatorException("no api key set in real-time.provider.api-key");
        }

        JsonArray texts = new JsonArray();
        texts.add(text);

        JsonObject body = new JsonObject();
        body.add("text", texts);
        body.addProperty("target_lang", language);

        Request request = new Request.Builder()
                .url(endpoint)
                .header("Authorization", "DeepL-Auth-Key " + apiKey)
                .post(jsonBody(body))
                .build();

        JsonArray translations = execute(request).getAsJsonObject().getAsJsonArray("translations");
        if (translations == null || translations.size() == 0) {
            return null;
        }

        return translations.get(0).getAsJsonObject().get("text").getAsString();
    }

}

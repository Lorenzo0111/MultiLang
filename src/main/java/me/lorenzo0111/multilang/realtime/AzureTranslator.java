package me.lorenzo0111.multilang.realtime;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import okhttp3.HttpUrl;
import okhttp3.Request;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Azure AI Translator (Microsoft Translator) v3.
 * @see <a href="https://learn.microsoft.com/azure/ai-services/translator/reference/v3-0-translate">Azure Translator reference</a>
 */
public class AzureTranslator extends HttpTranslator {
    private final String apiKey;
    private final String region;

    public AzureTranslator(@NotNull String apiKey, @Nullable String region) {
        super("Azure Translator");
        this.apiKey = apiKey.trim();
        this.region = region == null ? "" : region.trim();
    }

    @Override
    protected @Nullable String request(@NotNull String text, @NotNull String language) throws Exception {
        if (apiKey.isEmpty()) {
            throw new TranslatorException("no api key set in real-time.provider.api-key");
        }

        HttpUrl url = new HttpUrl.Builder()
                .scheme("https")
                .host("api.cognitive.microsofttranslator.com")
                .addPathSegment("translate")
                .addQueryParameter("api-version", "3.0")
                .addQueryParameter("to", language)
                .build();

        JsonObject entry = new JsonObject();
        entry.addProperty("Text", text);
        JsonArray body = new JsonArray();
        body.add(entry);

        Request.Builder request = new Request.Builder()
                .url(url)
                .header("Ocp-Apim-Subscription-Key", apiKey)
                .post(jsonBody(body));

        // Required for regional and multi-service resources, must be omitted for global ones
        if (!region.isEmpty()) {
            request.header("Ocp-Apim-Subscription-Region", region);
        }

        JsonArray results = execute(request.build()).getAsJsonArray();
        if (results.size() == 0) return null;

        JsonArray translations = results.get(0).getAsJsonObject().getAsJsonArray("translations");
        if (translations == null || translations.size() == 0) return null;

        return translations.get(0).getAsJsonObject().get("text").getAsString();
    }

}

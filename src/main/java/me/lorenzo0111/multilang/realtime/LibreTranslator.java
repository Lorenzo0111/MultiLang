package me.lorenzo0111.multilang.realtime;

import com.google.gson.JsonObject;
import okhttp3.HttpUrl;
import okhttp3.Request;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * LibreTranslate translator, usually pointed to a self-hosted instance.
 * @see <a href="https://docs.libretranslate.com">LibreTranslate documentation</a>
 */
public class LibreTranslator extends HttpTranslator {
    private final HttpUrl endpoint;
    private final String apiKey;

    public LibreTranslator(@NotNull String url, @Nullable String apiKey) {
        super("LibreTranslate");

        HttpUrl base = HttpUrl.parse(url.trim());
        this.endpoint = base == null ? null : base.newBuilder().addPathSegment("translate").build();
        this.apiKey = apiKey == null ? "" : apiKey.trim();
    }

    @Override
    protected @Nullable String request(@NotNull String text, @NotNull String language) throws Exception {
        if (endpoint == null) {
            throw new TranslatorException("invalid url set in real-time.libretranslate.url");
        }

        JsonObject body = new JsonObject();
        body.addProperty("q", text);
        body.addProperty("source", "auto");
        body.addProperty("target", language);
        body.addProperty("format", "text");
        if (!apiKey.isEmpty()) body.addProperty("api_key", apiKey);

        Request request = new Request.Builder()
                .url(endpoint)
                .post(jsonBody(body))
                .build();

        JsonObject json = execute(request).getAsJsonObject();
        if (!json.has("translatedText")) {
            throw new TranslatorException("unexpected response: " + json);
        }

        return json.get("translatedText").getAsString();
    }
}

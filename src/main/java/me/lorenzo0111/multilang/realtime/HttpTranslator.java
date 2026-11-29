package me.lorenzo0111.multilang.realtime;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import me.lorenzo0111.multilang.MultiLangPlugin;
import me.lorenzo0111.multilang.api.objects.ITranslator;
import me.lorenzo0111.multilang.utils.RegexChecker;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

/**
 * Base class for translators backed by an HTTP API.
 * Handles input validation, logging and error handling, so implementations only build the request.
 */
public abstract class HttpTranslator implements ITranslator {
    protected static final MediaType JSON = MediaType.get("application/json; charset=utf-8");

    // Shared between translators so they reuse the same connection pool
    protected static final OkHttpClient CLIENT = new OkHttpClient()
            .newBuilder()
            // Chat messages wait for the translation, so a slow response must not hold them for long
            .connectTimeout(3, TimeUnit.SECONDS)
            .callTimeout(5, TimeUnit.SECONDS)
            .build();

    private final String name;

    protected HttpTranslator(@NotNull String name) {
        this.name = name;
    }

    @Override
    public final String translate(String text, String language) {
        if (text == null || text.isEmpty() || language == null || language.isEmpty()) {
            return null;
        }

        if (RegexChecker.isUrl(text)) {
            return text;
        }

        MultiLangPlugin.getInstance().debug("Translating with " + name + ": " + text + " to " + language);

        try {
            String translation = request(text, language);

            if (translation == null || translation.isEmpty()) {
                MultiLangPlugin.getInstance().debug("Request returned no translation. Returning null");
                return null;
            }

            MultiLangPlugin.getInstance().debug("Request returned: " + translation);
            return translation;
        } catch (TranslatorException e) {
            MultiLangPlugin.getInstance().getLogger().severe(name + " translation failed: " + e.getMessage());
        } catch (Exception e) {
            MultiLangPlugin.getInstance().getLogger().severe(name + " translation failed: " + e);
        }

        return null;
    }

    /**
     * @return the translated text, or null if the service returned no translation
     */
    protected abstract @Nullable String request(@NotNull String text, @NotNull String language) throws Exception;

    protected static @NotNull RequestBody jsonBody(@NotNull JsonElement json) {
        return RequestBody.create(json.toString(), JSON);
    }

    /**
     * Executes the request and parses the response as json.
     * @throws TranslatorException if the service answered with an error status
     */
    protected static @NotNull JsonElement execute(@NotNull Request request) throws IOException, TranslatorException {
        try (Response response = CLIENT.newCall(request).execute()) {
            ResponseBody body = response.body();
            String content = body == null ? "" : body.string();

            if (!response.isSuccessful()) {
                throw new TranslatorException("HTTP " + response.code() + " " + content);
            }

            return new JsonParser().parse(content);
        }
    }

    protected static class TranslatorException extends Exception {
        public TranslatorException(String message) {
            super(message);
        }
    }
}

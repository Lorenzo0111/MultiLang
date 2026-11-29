package me.lorenzo0111.multilang.realtime;

import me.lorenzo0111.multilang.MultiLangPlugin;
import me.lorenzo0111.multilang.api.objects.ITranslator;
import me.lorenzo0111.multilang.api.objects.Locale;
import me.lorenzo0111.multilang.api.objects.LocalizedString;
import me.lorenzo0111.multilang.database.DatabaseManager;
import me.lorenzo0111.multilang.exceptions.ApiException;
import me.lorenzo0111.multilang.utils.RegexChecker;
import org.bukkit.ChatColor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.regex.Pattern;

public class TranslatorConfig {
    private final Map<String, ITranslator> translators = new HashMap<>();
    private final List<Pattern> patterns = new ArrayList<>();
    private final Map<String, LocalizedString> cache = new ConcurrentHashMap<>();
    private volatile boolean cacheLoaded = false;
    private boolean isEnabled = false;
    private boolean canRegister = false;
    private boolean useCache = false;
    private String inUse = null;
    private boolean translateServer = false;

    public void registerTranslator(String id, ITranslator translator) {
        if (!this.canRegister) {
            throw new ApiException("Cannot register translator after config has been loaded");
        }

        this.translators.put(id.toLowerCase(), translator);
    }


    public void canRegister(boolean canRegister) {
        this.canRegister = canRegister;
    }

    public void setInUse(@NotNull String inUse) {
        if (!translators.containsKey(inUse.toLowerCase())) {
            throw new ApiException("Translator with id " + inUse + " does not exist: " + translators.keySet());
        }

        this.inUse = inUse.toLowerCase();
    }

    public boolean isUseCache() {
        return useCache;
    }

    public void setUseCache(boolean useCache) {
        this.useCache = useCache;
    }

    public boolean isEnabled() {
        return isEnabled;
    }

    public void setEnabled(boolean enabled) {
        isEnabled = enabled;
    }

    public void setPatterns(@NotNull List<String> patterns) {
        for (String pattern : patterns) {
            this.patterns.add(Pattern.compile(pattern));
        }
    }

    public void setTranslateServer(boolean translateServer) {
        this.translateServer = translateServer;
    }

    public boolean isTranslateServer() {
        return translateServer;
    }

    public @Nullable String translate(Locale locale, String text) {
        if (inUse == null) {
            return null;
        }

        if (text == null || text.trim().isEmpty() || RegexChecker.contains(text, patterns)) {
            return null;
        }

        if (useCache) {
            String cache = tryFromCache(locale, text);
            if (cache != null) {
                return cache;
            }
        }

        String string = keepWhitespace(text, this.translators.get(inUse).translate(text, locale.getLocaleID()));
        if (useCache && string != null) {
            String newText = ChatColor.stripColor(text);

            cache.computeIfAbsent(newText, (key) -> new LocalizedString("temp", key, new ConcurrentHashMap<>()))
                    .getLocales()
                    .put(locale, string);
        }

        return string;
    }

    public @Nullable String tryFromCache(Locale locale, String text) {
        if (!useCache) return null;

        LocalizedString localizedString = cache.get(ChatColor.stripColor(text));
        MultiLangPlugin.getInstance().debug("String from cache for " + text +  " is " + localizedString);
        if (localizedString != null) {
            String translation = localizedString.getLocales().get(locale);
            if (translation != null) {
                MultiLangPlugin.getInstance().debug("Using cached translation for " + text + " in " + locale.getLocaleID() + ": " + translation);
                return keepWhitespace(text, translation);
            }
        }

        return null;
    }

    // Translators trim the text, but components rely on surrounding spaces to separate each other
    private static @Nullable String keepWhitespace(@NotNull String original, @Nullable String translation) {
        if (translation == null) return null;

        int start = 0;
        while (start < original.length() && Character.isWhitespace(original.charAt(start))) start++;

        int end = original.length();
        while (end > start && Character.isWhitespace(original.charAt(end - 1))) end--;

        return original.substring(0, start) + translation.trim() + original.substring(end);
    }

    public boolean testConnection() {
        if (!isEnabled || inUse == null) return true;

        return translators.get(inUse).testConnection();
    }

    public void loadCache(@NotNull DatabaseManager database) {
        database.getCache().whenComplete((data, throwable) -> {
            if (throwable != null || data == null) {
                MultiLangPlugin.getInstance().getLogger().log(Level.WARNING, "Failed to load cache", throwable);
                return;
            }

            // Keep the translations that have been requested before the cache was loaded
            data.forEach((text, saved) -> this.cache.merge(text, saved, (current, loaded) -> {
                loaded.getLocales().forEach(current.getLocales()::putIfAbsent);
                return current;
            }));
            this.cacheLoaded = true;
        });
    }

    public boolean isCacheLoaded() {
        return cacheLoaded;
    }

    /**
     * Keep the cache of the previous configuration when the plugin is reloaded
     */
    public void copyCache(@NotNull TranslatorConfig previous) {
        this.cache.putAll(previous.cache);
        this.cacheLoaded = previous.cacheLoaded;
    }

    public void saveCache(@NotNull DatabaseManager database) {
        if (!canSaveCache()) return;

        database.updateCacheTable(cache);
    }

    public void saveCacheSync(@NotNull DatabaseManager database) {
        if (!canSaveCache()) return;

        database.updateCacheTableSync(cache);
    }

    // Saving replaces the whole table, so it would delete the translations that have not been loaded
    private boolean canSaveCache() {
        return useCache && cacheLoaded;
    }

    public void clearCache(@NotNull DatabaseManager database) {
        this.cache.clear();
        database.getCacheTable().clear();
    }
}

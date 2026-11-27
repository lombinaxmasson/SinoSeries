package games.moegirl.sinocraft.sinocore.gui.widgets;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;
import games.moegirl.sinocraft.sinocore.SinoCorePlatform;
import games.moegirl.sinocraft.sinocore.gui.widgets.entry.AbstractWidgetEntry;
import games.moegirl.sinocraft.sinocore.utility.Resources;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

@SuppressWarnings("UnreachableCode")
public class WidgetLoader {

    private static final Map<String, MapCodec<? extends AbstractWidgetEntry>> CODEC_MAP = new HashMap<>();
    private static final Map<Class<?>, String> CODEC_NAME_MAP = new HashMap<>();

    public static final Codec<AbstractWidgetEntry> WIDGET_CODEC = Codec.STRING.dispatch(AbstractWidgetEntry::getType, CODEC_MAP::get);

    /**
     * 每次调用 loadWidgets 都重新从硬盘加载
     */
    public static boolean FORCE_RELOAD_WIDGETS = SinoCorePlatform.isDevelopmentEnvironment();

    static {
        for (Class<?> subclass : AbstractWidgetEntry.class.getPermittedSubclasses()) {
            try {
                MapCodec<? extends AbstractWidgetEntry> codec =
                        (MapCodec<? extends AbstractWidgetEntry>) subclass.getField("CODEC").get(null);
                String className = subclass.getSimpleName();
                String name = className.substring(0, className.length() - "Entry".length()).toLowerCase(Locale.ROOT);
                CODEC_MAP.put(name, codec);
                CODEC_NAME_MAP.put(subclass, name);
            } catch (IllegalAccessException | NoSuchFieldException e) {
                throw new RuntimeException(e);
            }
        }
    }

    private static final Map<ResourceLocation, Widgets> WIDGETS = new HashMap<>();
    private static final Map<ResourceLocation, Widgets> BUNDLED_WIDGETS = new HashMap<>();

    /**
     * 从 GUI json 文件加载 Widgets 对象
     *
     * @param name 文件路径
     * @return 从 resources 中加载的 Widgets 对象
     */
    public static synchronized Widgets loadWidgets(ResourceLocation name) {
        if (!SinoCorePlatform.isClient()) {
            return loadBundledWidgets(name);
        }
        return loadWidgets(name, WIDGETS, true);
    }

    /** Loads the layout shipped with the mod on either side. */
    public static synchronized Widgets loadBundledWidgets(ResourceLocation name) {
        return loadWidgets(name, BUNDLED_WIDGETS, false);
    }

    private static Widgets loadWidgets(ResourceLocation name, Map<ResourceLocation, Widgets> cache, boolean allowOverrides) {
        Widgets cached = cache.get(name);
        if (!FORCE_RELOAD_WIDGETS && cached != null) {
            return cached;
        }
        ResourceLocation jsonFile = ResourceLocation.fromNamespaceAndPath(name.getNamespace(), name.getPath() + ".json");
        try (BufferedReader reader = openWidgetFile(jsonFile, allowOverrides)
                .orElseThrow(() -> new RuntimeException("Failed to load widget " + name + ": " + jsonFile + " not found"))) {
            JsonElement jsonElement = JsonParser.parseReader(reader);
            Widgets widgets = Widgets.CODEC.decode(JsonOps.INSTANCE, jsonElement)
                    .getOrThrow(err -> {
                        throw new RuntimeException("Failed to load widget " + name + ": " + err);
                    })
                    .getFirst();
            widgets.setTexture(ResourceLocation.fromNamespaceAndPath(name.getNamespace(), name.getPath() + ".png"));
            cache.put(name, widgets);
            return widgets;
        } catch (IOException e) {
            throw new RuntimeException("Failed to load widget " + name + " (" + jsonFile + ")", e);
        }
    }

    /**
     * 客户端优先从资源管理器读取（允许资源包覆盖），其余情况回退到模组 classpath。
     * <p>
     * 专用服务器的资源管理器只包含 data 包，读不到 assets，因此不能依赖它加载 GUI 定义。
     */
    private static Optional<BufferedReader> openWidgetFile(ResourceLocation file, boolean allowOverrides) throws IOException {
        if (allowOverrides) {
            Optional<Resource> resource = Resources.getResourceManager().getResource(file);
            if (resource.isPresent()) {
                return Optional.of(resource.get().openAsReader());
            }
        }

        InputStream stream = WidgetLoader.class.getClassLoader()
                .getResourceAsStream("assets/" + file.getNamespace() + "/" + file.getPath());
        if (stream == null) {
            return Optional.empty();
        }
        return Optional.of(new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8)));
    }

    /**
     * 重新加载所有 json 文件
     */
    public static synchronized void reloadAllWidgets() {
        List<ResourceLocation> names = new ArrayList<>(WIDGETS.keySet());
        WIDGETS.clear();
        for (ResourceLocation name : names) {
            loadWidgets(name);
        }
        List<ResourceLocation> bundledNames = new ArrayList<>(BUNDLED_WIDGETS.keySet());
        BUNDLED_WIDGETS.clear();
        for (ResourceLocation name : bundledNames) {
            loadBundledWidgets(name);
        }
    }

    public static String getTypeName(Class<? extends AbstractWidgetEntry> entryClass) {
        return CODEC_NAME_MAP.get(entryClass);
    }
}

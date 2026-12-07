package dev.sixik.sdmshop2.gametest;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.MethodNode;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Проверяет, что цели миксинов мода существуют в текущей версии Minecraft, по байткоду: классы
 * миксинов и их цели читаются как ресурсы и не загружаются. Поэтому на сервере проверяются и
 * клиентские миксины, которые сам Mixin применил бы только при запуске клиента.
 * <p>
 * Проверяются имена: целевой класс, методы {@code @Inject}/{@code @Redirect}/{@code @Modify*}/
 * {@code @WrapOperation} и т.п., поля {@code @Accessor} и методы {@code @Invoker}. Сигнатуры
 * проверяет сам Mixin при применении.
 */
public final class MixinTargetValidator {

    private static final String MIXIN = "Lorg/spongepowered/asm/mixin/Mixin;";
    private static final String ACCESSOR = "Lorg/spongepowered/asm/mixin/gen/Accessor;";
    private static final String INVOKER = "Lorg/spongepowered/asm/mixin/gen/Invoker;";
    /** Аннотации инжекторов: у всех цель задаётся атрибутом {@code method}. */
    private static final Set<String> INJECTORS = Set.of(
            "Lorg/spongepowered/asm/mixin/injection/Inject;",
            "Lorg/spongepowered/asm/mixin/injection/Redirect;",
            "Lorg/spongepowered/asm/mixin/injection/ModifyArg;",
            "Lorg/spongepowered/asm/mixin/injection/ModifyArgs;",
            "Lorg/spongepowered/asm/mixin/injection/ModifyConstant;",
            "Lorg/spongepowered/asm/mixin/injection/ModifyVariable;",
            "Lcom/llamalad7/mixinextras/injector/ModifyExpressionValue;",
            "Lcom/llamalad7/mixinextras/injector/ModifyReturnValue;",
            "Lcom/llamalad7/mixinextras/injector/WrapWithCondition;",
            "Lcom/llamalad7/mixinextras/injector/v2/WrapWithCondition;",
            "Lcom/llamalad7/mixinextras/injector/wrapoperation/WrapOperation;",
            "Lcom/llamalad7/mixinextras/injector/wrapmethod/WrapMethod;"
    );

    private MixinTargetValidator() {
    }

    /**
     * @param configName ресурс конфигурации миксинов, например {@code sdmshop2.mixins.json}.
     * @return описания проблем; пустой список, если все цели найдены.
     */
    public static List<String> validate(String configName) {
        List<String> problems = new ArrayList<>();
        JsonObject config;
        try (InputStream in = resource(configName)) {
            if (in == null) return List.of("Mixin config " + configName + " not found");
            config = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException | RuntimeException exception) {
            return List.of("Mixin config " + configName + " is unreadable: " + exception);
        }

        String pkg = config.get("package").getAsString();
        for (String section : List.of("mixins", "client", "server")) {
            JsonElement list = config.get(section);
            if (!(list instanceof JsonArray array)) continue;
            for (JsonElement entry : array) {
                validateMixin(pkg + "." + entry.getAsString(), problems);
            }
        }
        return problems;
    }

    private static void validateMixin(String mixinClass, List<String> problems) {
        ClassNode mixin = readClass(mixinClass.replace('.', '/'));
        if (mixin == null) {
            problems.add(mixinClass + ": mixin class not found");
            return;
        }

        List<String> targets = targets(mixin);
        if (targets.isEmpty()) {
            problems.add(mixinClass + ": no @Mixin targets");
            return;
        }

        for (String target : targets) {
            ClassNode targetNode = readClass(target);
            if (targetNode == null) {
                problems.add(mixinClass + ": target class " + target + " not found");
                continue;
            }
            Set<String> methods = new HashSet<>();
            for (MethodNode method : targetNode.methods) methods.add(method.name);
            Set<String> fields = new HashSet<>();
            for (FieldNode field : targetNode.fields) fields.add(field.name);

            for (MethodNode method : mixin.methods) {
                for (AnnotationNode annotation : annotations(method)) {
                    if (INJECTORS.contains(annotation.desc)) {
                        for (String selector : strings(annotation, "method")) {
                            String name = selectorName(selector);
                            if (!name.isEmpty() && !methods.contains(name)) {
                                problems.add(mixinClass + "#" + method.name + ": method '" + selector + "' not found in " + target);
                            }
                        }
                    } else if (ACCESSOR.equals(annotation.desc)) {
                        String field = memberName(annotation, method.name);
                        if (!fields.contains(field)) {
                            problems.add(mixinClass + "#" + method.name + ": field '" + field + "' not found in " + target);
                        }
                    } else if (INVOKER.equals(annotation.desc)) {
                        String invoked = memberName(annotation, method.name);
                        if (!methods.contains(invoked)) {
                            problems.add(mixinClass + "#" + method.name + ": method '" + invoked + "' not found in " + target);
                        }
                    }
                }
            }
        }
    }

    /** Цели из {@code @Mixin(value = ..., targets = ...)} во внутреннем формате имён. */
    private static List<String> targets(ClassNode mixin) {
        List<String> targets = new ArrayList<>();
        for (AnnotationNode annotation : annotations(mixin.visibleAnnotations, mixin.invisibleAnnotations)) {
            if (!MIXIN.equals(annotation.desc)) continue;
            for (Object value : list(annotation, "value")) {
                if (value instanceof Type type) targets.add(type.getInternalName());
            }
            for (String name : strings(annotation, "targets")) {
                targets.add(name.replace('.', '/'));
            }
        }
        return targets;
    }

    /** Имя метода из селектора: {@code owner;name(desc)} / {@code name(desc)} / {@code name}. */
    private static String selectorName(String selector) {
        String name = selector;
        int owner = name.indexOf(';');
        if (owner >= 0 && owner < name.indexOf('(') ) name = name.substring(owner + 1);
        int desc = name.indexOf('(');
        if (desc >= 0) name = name.substring(0, desc);
        int colon = name.indexOf(':');
        if (colon >= 0) name = name.substring(0, colon);
        return name.trim();
    }

    /** Имя члена из {@code value} аннотации либо из имени метода без префикса get/set/is/call/invoke. */
    private static String memberName(AnnotationNode annotation, String methodName) {
        List<String> explicit = strings(annotation, "value");
        if (!explicit.isEmpty() && !explicit.get(0).isEmpty()) return explicit.get(0);
        for (String prefix : List.of("get", "set", "is", "call", "invoke")) {
            if (methodName.startsWith(prefix) && methodName.length() > prefix.length()
                    && Character.isUpperCase(methodName.charAt(prefix.length()))) {
                String rest = methodName.substring(prefix.length());
                return Character.toLowerCase(rest.charAt(0)) + rest.substring(1);
            }
        }
        return methodName;
    }

    private static List<AnnotationNode> annotations(MethodNode method) {
        return annotations(method.visibleAnnotations, method.invisibleAnnotations);
    }

    @SafeVarargs
    private static List<AnnotationNode> annotations(List<AnnotationNode>... lists) {
        List<AnnotationNode> all = new ArrayList<>();
        for (List<AnnotationNode> list : lists) {
            if (list != null) all.addAll(list);
        }
        return all;
    }

    private static List<?> list(AnnotationNode annotation, String key) {
        if (annotation.values == null) return List.of();
        for (int i = 0; i + 1 < annotation.values.size(); i += 2) {
            if (key.equals(annotation.values.get(i))) {
                Object value = annotation.values.get(i + 1);
                return value instanceof List<?> list ? list : List.of(value);
            }
        }
        return List.of();
    }

    private static List<String> strings(AnnotationNode annotation, String key) {
        List<String> result = new ArrayList<>();
        for (Object value : list(annotation, key)) {
            if (value instanceof String string) result.add(string);
        }
        return result;
    }

    private static ClassNode readClass(String internalName) {
        try (InputStream in = resource(internalName + ".class")) {
            if (in == null) return null;
            ClassNode node = new ClassNode();
            new ClassReader(in.readAllBytes()).accept(node, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            return node;
        } catch (IOException exception) {
            return null;
        }
    }

    /** Ищет ресурс в загрузчике мода, затем в загрузчике Minecraft и в контекстном. */
    private static InputStream resource(String name) {
        for (ClassLoader loader : new ClassLoader[]{
                MixinTargetValidator.class.getClassLoader(),
                net.minecraft.server.MinecraftServer.class.getClassLoader(),
                Thread.currentThread().getContextClassLoader()}) {
            if (loader == null) continue;
            InputStream in = loader.getResourceAsStream(name);
            if (in != null) return in;
        }
        return null;
    }
}

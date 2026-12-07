package dev.sixik.sdmshop2;

//? if >=26.1 {
/*import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentInitializers;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
*///?}

/**
 * Тестовая замена загрузки датапаков. С 26.1 компоненты предметов привязываются только при загрузке
 * данных (им нужны реестры и теги), поэтому в юнит-тестах их надо привязать вручную: реестры берутся
 * из кода ({@code VanillaRegistries}), а отсутствующие теги считаются пустыми.
 */
public final class TestRegistries {

    private static boolean bound;

    private TestRegistries() {
    }

    public static synchronized void bindItemComponents() {
        if (bound) return;
        bound = true;
        //? if >=26.3 {
        /*HolderLookup.Provider world = VanillaRegistries.createWorldLookup();
        Stream<HolderLookup.RegistryLookup<?>> code = Stream.concat(
                world.listRegistries(), VanillaRegistries.createReloadableLookup(world).listRegistries());
        *///?} else if >=26.1 {
        /*Stream<HolderLookup.RegistryLookup<?>> code = VanillaRegistries.createLookup().listRegistries();
        *///?}
        //? if >=26.1 {
        /*Set<ResourceKey<?>> keys = new HashSet<>();
        Stream<HolderLookup.RegistryLookup<?>> lookups = Stream.concat(
                code,
                RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY).listRegistries()
        ).filter(lookup -> keys.add(lookup.key())).map(TestRegistries::withEmptyTags);
        HolderLookup.Provider provider = HolderLookup.Provider.create(lookups);
        BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(provider)
                .forEach(DataComponentInitializers.PendingComponents::apply);
        *///?}
    }

    //? if >=26.1 {
    /*private static <T> HolderLookup.RegistryLookup<?> withEmptyTags(HolderLookup.RegistryLookup<T> parent) {
        return new HolderLookup.RegistryLookup.Delegate<T>() {
            @Override
            public HolderLookup.RegistryLookup<T> parent() {
                return parent;
            }

            @Override
            public Optional<HolderSet.Named<T>> get(TagKey<T> tag) {
                return Optional.of(parent.get(tag).orElseGet(() -> HolderSet.emptyNamed(parent, tag)));
            }
        };
    }
    *///?}
}

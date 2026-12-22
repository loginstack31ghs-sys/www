package com.skilecraft.woolwars.map;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.lang.reflect.Method;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.plugin.Plugin;

/** Istege bagli WorldEdit baglantisi (reflection; derleme bagimliligi yok). */
public final class Schematics {
    private Schematics() {}

    public static void paste(File file, World world, int x, int y, int z) throws Exception {
        Plugin we = Bukkit.getPluginManager().getPlugin("WorldEdit");
        if (we == null) throw new IllegalStateException("WorldEdit kurulu degil");
        ClassLoader cl = we.getClass().getClassLoader();
        Class<?> formats = Class.forName("com.sk89q.worldedit.extent.clipboard.io.ClipboardFormats", true, cl);
        Class<?> format = Class.forName("com.sk89q.worldedit.extent.clipboard.io.ClipboardFormat", true, cl);
        Class<?> reader = Class.forName("com.sk89q.worldedit.extent.clipboard.io.ClipboardReader", true, cl);
        Class<?> clipboard = Class.forName("com.sk89q.worldedit.extent.clipboard.Clipboard", true, cl);
        Class<?> weWorld = Class.forName("com.sk89q.worldedit.world.World", true, cl);
        Class<?> adapter = Class.forName("com.sk89q.worldedit.bukkit.BukkitAdapter", true, cl);
        Class<?> worldEdit = Class.forName("com.sk89q.worldedit.WorldEdit", true, cl);
        Class<?> session = Class.forName("com.sk89q.worldedit.EditSession", true, cl);
        Class<?> holder = Class.forName("com.sk89q.worldedit.session.ClipboardHolder", true, cl);
        Class<?> vector = Class.forName("com.sk89q.worldedit.math.BlockVector3", true, cl);
        Class<?> operation = Class.forName("com.sk89q.worldedit.function.operation.Operation", true, cl);
        Class<?> operations = Class.forName("com.sk89q.worldedit.function.operation.Operations", true, cl);
        Class<?> builder = Class.forName("com.sk89q.worldedit.session.PasteBuilder", true, cl);

        Object found = formats.getMethod("findByFile", File.class).invoke(null, file);
        if (found == null) throw new IllegalStateException("Schematic formati taninmadi");
        Object clip;
        try (InputStream in = new FileInputStream(file);
             AutoCloseable r = (AutoCloseable) format.getMethod("getReader", InputStream.class).invoke(found, in)) {
            clip = reader.getMethod("read").invoke(r);
        }
        Object instance = worldEdit.getMethod("getInstance").invoke(null);
        Object adapted = adapter.getMethod("adapt", World.class).invoke(null, world);
        Method newSession = worldEdit.getMethod("newEditSession", weWorld);
        try (AutoCloseable edit = (AutoCloseable) newSession.invoke(instance, adapted)) {
            Object h = holder.getConstructor(clipboard).newInstance(clip);
            Object paste = holder.getMethod("createPaste",
                    Class.forName("com.sk89q.worldedit.extent.Extent", true, cl)).invoke(h, session.cast(edit));
            builder.getMethod("to", vector).invoke(paste,
                    vector.getMethod("at", int.class, int.class, int.class).invoke(null, x, y, z));
            operations.getMethod("complete", operation).invoke(null, builder.getMethod("build").invoke(paste));
        }
    }
}

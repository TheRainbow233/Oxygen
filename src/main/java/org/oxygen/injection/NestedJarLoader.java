package org.oxygen.injection;

import net.minecraft.launchwrapper.Launch;
import net.minecraft.launchwrapper.LaunchClassLoader;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

public final class NestedJarLoader {

    private static final String NESTED_PREFIX = "META-INF/jar/";
    private static final String CACHE_DIR = "config/oxygen/libs";

    private NestedJarLoader() {
    }

    public static void load() {
        try {
            File selfJar = selfJar();
            if (selfJar == null) {
                return;
            }

            File cacheDir = new File(System.getProperty("user.dir", "."), CACHE_DIR);
            List<URL> urls = extract(selfJar, cacheDir);
            if (urls.isEmpty()) {
                return;
            }

            LaunchClassLoader loader = Launch.classLoader;
            if (loader == null) {
                ClassLoader contextLoader = NestedJarLoader.class.getClassLoader();
                if (!(contextLoader instanceof LaunchClassLoader)) {
                    return;
                }
                loader = (LaunchClassLoader) contextLoader;
            }
            for (URL url : urls) {
                loader.addURL(url);
            }
        } catch (Throwable t) {
            System.err.println("[Oxygen] 嵌套依赖加载失败: " + t);
            t.printStackTrace();
        }
    }

    private static File selfJar() {
        try {
            URL resource = NestedJarLoader.class.getResource("NestedJarLoader.class");
            if (resource != null) {
                String spec = resource.toString();
                if (spec.startsWith("jar:")) {
                    int separator = spec.indexOf("!/");
                    if (separator > 4) {
                        URL jarUrl = new URL(spec.substring(4, separator));
                        File file = new File(jarUrl.toURI());
                        if (file.isFile()) {
                            return file;
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
        }

        try {
            ClassLoader loader = NestedJarLoader.class.getClassLoader();
            if (loader instanceof URLClassLoader) {
                for (URL url : ((URLClassLoader) loader).getURLs()) {
                    if (!"file".equalsIgnoreCase(url.getProtocol())) {
                        continue;
                    }
                    File candidate;
                    try {
                        candidate = new File(url.toURI());
                    } catch (Exception e) {
                        continue;
                    }
                    if (candidate.isFile()
                            && candidate.getName().toLowerCase(Locale.ROOT).endsWith(".jar")
                            && containsNestedJars(candidate)) {
                        return candidate;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static boolean containsNestedJars(File jarFile) {
        JarFile jar = null;
        try {
            jar = new JarFile(jarFile);
            Enumeration<JarEntry> entries = jar.entries();
            while (entries.hasMoreElements()) {
                String name = entries.nextElement().getName();
                if (name.startsWith(NESTED_PREFIX) && name.toLowerCase(Locale.ROOT).endsWith(".jar")) {
                    return true;
                }
            }
        } catch (Throwable ignored) {
        } finally {
            if (jar != null) {
                try {
                    jar.close();
                } catch (IOException ignored) {
                }
            }
        }
        return false;
    }

    private static List<URL> extract(File selfJar, File cacheDir) throws IOException {
        List<URL> urls = new ArrayList<URL>();
        JarFile jar = new JarFile(selfJar);
        try {
            Enumeration<JarEntry> entries = jar.entries();
            while (entries.hasMoreElements()) {
                JarEntry entry = entries.nextElement();
                String name = entry.getName();
                if (entry.isDirectory()
                        || !name.startsWith(NESTED_PREFIX)
                        || !name.toLowerCase(Locale.ROOT).endsWith(".jar")) {
                    continue;
                }

                String fileName = name.substring(NESTED_PREFIX.length()).replace('/', '_');
                File target = new File(cacheDir, fileName);

                boolean needExtract = !target.isFile()
                        || entry.getSize() < 0
                        || target.length() != entry.getSize();

                if (needExtract) {
                    if (!cacheDir.isDirectory() && !cacheDir.mkdirs()) {
                        throw new IOException("无法创建目录: " + cacheDir);
                    }
                    writeAtomically(jar.getInputStream(entry), target);
                }
                urls.add(target.toURI().toURL());
            }
        } finally {
            jar.close();
        }
        return urls;
    }

    private static void writeAtomically(InputStream input, File target) throws IOException {
        File temp = new File(target.getParentFile(), target.getName() + ".tmp");
        OutputStream output = new FileOutputStream(temp);
        try {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) != -1) {
                output.write(buffer, 0, read);
            }
        } finally {
            try {
                input.close();
            } catch (IOException ignored) {
            }
            output.close();
        }
        if (target.exists() && !target.delete()) {
            throw new IOException("无法覆盖: " + target);
        }
        if (!temp.renameTo(target)) {
            throw new IOException("无法重命名: " + temp);
        }
    }
}

package space.muchogdps.sdk;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Collections;

final class LegacyMods {
    private static final String ENTRY = "mucho_mod_init_v1";
    private static final long MAX_BYTES = 32L * 1024 * 1024;

    private LegacyMods() {}

    static File directory(Context context) throws IOException {
        File directory = new File(context.getFilesDir(), "legacy-mods-x86");
        if (!directory.isDirectory() && !directory.mkdirs() && !directory.isDirectory()) {
            throw new IOException("Cannot create the native mod directory");
        }
        return directory;
    }

    static File[] installed(Context context) throws IOException {
        File[] files = directory(context).listFiles(file -> file.isFile() && file.getName().endsWith(".so"));
        if (files == null) throw new IOException("Cannot list native mods");
        Arrays.sort(files);
        return files;
    }

    static String install(Context context, Uri source) throws IOException {
        String name = null;
        try (Cursor cursor = context.getContentResolver().query(source,
                new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) name = cursor.getString(0);
        }
        if (name == null || !name.matches("[a-zA-Z0-9_][a-zA-Z0-9_.-]{0,95}\\.so")) {
            throw new IOException("Choose a .so with a filename containing letters, digits, dots, dashes or underscores");
        }

        File directory = directory(context);
        File staging = File.createTempFile("import-", ".tmp", directory);
        try {
            try (InputStream in = context.getContentResolver().openInputStream(source);
                 FileOutputStream out = new FileOutputStream(staging)) {
                if (in == null) throw new IOException("Cannot open native mod");
                LocalTestApk.transfer(in, out, MAX_BYTES);
            }
            if (!ElfInspector.exported(staging, Collections.singleton(ENTRY), true).contains(ENTRY)) {
                throw new IOException("Missing export " + ENTRY);
            }
            if (!staging.setReadOnly()) throw new IOException("Cannot protect the native mod file");
            if (!staging.renameTo(new File(directory, name))) throw new IOException("Cannot install native mod");
            return name;
        } finally {
            staging.delete();
        }
    }
}

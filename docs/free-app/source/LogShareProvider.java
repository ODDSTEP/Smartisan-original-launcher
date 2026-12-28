package o;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;

/** 仅用于把缓存目录中的日志 ZIP 以 content:// 形式分享给邮件等应用。 */
public final class LogShareProvider extends ContentProvider {
    private static final String[] DEFAULT_COLS = new String[]{"_display_name", "_size"};

    @Override public boolean onCreate() { return true; }

    private File resolve(Uri uri) {
        if (uri == null) return null;
        String name = uri.getLastPathSegment();
        if (name == null || name.length() == 0) return null;
        if (name.contains("/") || name.contains("\\") || name.contains("..")) return null;
        if (getContext() == null) return null;
        File dir = new File(getContext().getCacheDir(), "logshare");
        File f = new File(dir, name);
        try {
            String dirPath = dir.getCanonicalPath();
            String filePath = f.getCanonicalPath();
            if (!filePath.startsWith(dirPath + File.separator)) return null;
        } catch (Throwable t) {
            return null;
        }
        return f.isFile() ? f : null;
    }

    @Override public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        File f = resolve(uri);
        if (f == null) return null;
        String[] cols = projection;
        if (cols == null || cols.length == 0) cols = DEFAULT_COLS;
        String[] out = new String[cols.length];
        Object[] values = new Object[cols.length];
        int n = 0;
        for (String col : cols) {
            if (OpenableColumns.DISPLAY_NAME.equals(col)) {
                out[n] = col;
                values[n] = f.getName();
                n++;
            } else if (OpenableColumns.SIZE.equals(col)) {
                out[n] = col;
                values[n] = f.length();
                n++;
            } else if ("_display_name".equals(col)) {
                out[n] = col;
                values[n] = f.getName();
                n++;
            } else if ("_size".equals(col)) {
                out[n] = col;
                values[n] = f.length();
                n++;
            }
        }
        String[] useCols = new String[n];
        Object[] useVals = new Object[n];
        System.arraycopy(out, 0, useCols, 0, n);
        System.arraycopy(values, 0, useVals, 0, n);
        MatrixCursor cursor = new MatrixCursor(useCols, 1);
        cursor.addRow(useVals);
        return cursor;
    }

    @Override public String getType(Uri uri) {
        return "application/zip";
    }

    @Override public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        File f = resolve(uri);
        if (f == null) throw new FileNotFoundException("log file not found");
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override public Uri insert(Uri uri, ContentValues values) { return null; }

    @Override public int delete(Uri uri, String selection, String[] selectionArgs) { return 0; }

    @Override public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) { return 0; }
}

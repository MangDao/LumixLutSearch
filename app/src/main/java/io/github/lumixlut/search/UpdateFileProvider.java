package io.github.lumixlut.search;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import android.webkit.MimeTypeMap;

import java.io.File;
import java.io.FileNotFoundException;
import java.util.HashMap;
import java.util.Map;

/**
 * 极简的「把本地文件借给别的应用读」的 Provider —— 替代 androidx 的 FileProvider。
 *
 * 【为什么不直接用 androidx.core.content.FileProvider】
 * 这个项目**刻意不引 androidx**（见 build.gradle 的注释），全部依赖只有
 * 一个 ffmpeg-kit。为了「检查更新」这一个功能把整个 androidx.core 拉进来
 * 不划算：包要变大，还多一条需要跟进的依赖。
 *
 * 我们自己要的东西其实很少：给系统安装器一个 content:// URI，
 * 授权它读一个 APK 文件。Provider 的核心就是 openFile() 返回 fd，
 * 剩下的（authority 校验、路径校验、MIME）几十行就能写完。
 *
 * 【安全边界】
 * - authority 用 `${applicationId}.fileprovider`，只在本应用内可达
 *   （manifest 里 exported=false）
 * - **只认 cache/update/ 下的文件**：进来的路径要再做一次规范化和前缀校验，
 *   防止 `../` 穿越到别处
 * - 只读打开（MODE_READ_ONLY），不接受写
 *
 * 【和 FileProvider 的差异】
 * FileProvider 支持 `<paths>` XML 配置多个根目录，还支持子目录授权。
 * 我们只有「更新包」这一个场景，硬编码到 cacheDir/update 就够了 ——
 * 如果以后要扩大范围，再补 XML 解析。
 */
public class UpdateFileProvider extends ContentProvider {

    /** 必须和 manifest 里的 authorities 一致。 */
    public static String authority(Context c) {
        return c.getPackageName() + ".fileprovider";
    }

    /** 允许外借的目录：externalCacheDir/update。 */
    private static File rootDir(Context c) {
        return new File(c.getExternalCacheDir(), "update");
    }

    /** 给某个文件生成 content:// URI。 */
    public static Uri uriFor(Context c, File f) {
        return new Uri.Builder()
                .scheme("content")
                .authority(authority(c))
                .appendPath(f.getName())
                .build();
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    /**
     * 把 URI 还原成文件，并做穿越校验。
     *
     * 校验逻辑：解析出来的绝对路径必须**以 root 的绝对路径开头**，
     * 否则就是越权。注意要比较规范化后的路径，不然 `update/../secret` 能绕过。
     */
    private File resolve(Uri uri) throws FileNotFoundException {
        Context c = getContext();
        if (c == null) throw new FileNotFoundException("no context");

        File root = rootDir(c);
        String name = uri.getLastPathSegment();
        if (name == null || name.isEmpty()) throw new FileNotFoundException("empty path");

        File target;
        try {
            target = new File(root, name).getCanonicalFile();
        } catch (Exception e) {
            throw new FileNotFoundException("bad path");
        }

        String rootPath;
        try {
            rootPath = root.getCanonicalPath();
        } catch (Exception e) {
            throw new FileNotFoundException("bad root");
        }

        // 必须真的在 root 内部（加分隔符，防止 /update-evil 这种前缀欺骗）
        if (!target.getPath().startsWith(rootPath + File.separator)) {
            throw new FileNotFoundException("outside root");
        }
        if (!target.exists() || !target.isFile()) {
            throw new FileNotFoundException("not found");
        }
        return target;
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        // 只允许读：安装器只需要读，写权限没有任何场景需要
        if (mode != null && mode.contains("w")) {
            throw new FileNotFoundException("read-only provider");
        }
        return ParcelFileDescriptor.open(resolve(uri), ParcelFileDescriptor.MODE_READ_ONLY);
    }

    /**
     * 查询文件元信息。
     *
     * 系统安装器会查 `OpenableColumns.DISPLAY_NAME` 和 `SIZE` 来决定
     * 显示什么名字、能不能装。不实现这个方法，部分 ROM 的安装器会拒收。
     */
    @Override
    public Cursor query(Uri uri, String[] projection, String selection,
                        String[] selectionArgs, String sortOrder) {
        File f;
        try {
            f = resolve(uri);
        } catch (FileNotFoundException e) {
            return null;
        }

        if (projection == null) {
            projection = new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE};
        }
        Map<String, Object> row = new HashMap<>();
        row.put(OpenableColumns.DISPLAY_NAME, f.getName());
        row.put(OpenableColumns.SIZE, f.length());

        MatrixCursor cursor = new MatrixCursor(projection, 1);
        Object[] values = new Object[projection.length];
        for (int i = 0; i < projection.length; i++) {
            values[i] = row.get(projection[i]);
        }
        cursor.addRow(values);
        return cursor;
    }

    @Override
    public String getType(Uri uri) {
        String name = uri.getLastPathSegment();
        if (name != null && name.toLowerCase().endsWith(".apk")) {
            return "application/vnd.android.package-archive";
        }
        String ext = MimeTypeMap.getFileExtensionFromUrl(name == null ? "" : name);
        String t = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext);
        return t == null ? "application/octet-stream" : t;
    }

    // ---- 其余方法用不到：这个 Provider 只读不写 ----

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        throw new UnsupportedOperationException("read-only provider");
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        throw new UnsupportedOperationException("read-only provider");
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        throw new UnsupportedOperationException("read-only provider");
    }
}

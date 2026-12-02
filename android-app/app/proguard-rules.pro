# 小步 R8/ProGuard 规则（release 构建启用）
-keepattributes SourceFile,LineNumberTable
-dontwarn androidx.room.paging.**
-dontwarn okhttp3.**
-dontwarn okio.**

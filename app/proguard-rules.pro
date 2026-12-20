# Preserve annotations and generic type signatures required by Retrofit & Gson
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod

-keepclassmembers class * {
    @androidx.annotation.Keep *;
}

# Preserve Gson-serialized fields (both @SerializedName and plain DTO field names)
-keepclassmembers class * {
    @com.google.gson.annotations.SerializedName <fields>;
}

# YouTube Data API v3 DTOs (YouTubeDto.kt)
-keep class com.resic.music.data.remote.YouTubeSearchResponse { *; }
-keep class com.resic.music.data.remote.YouTubeSearchItem { *; }
-keep class com.resic.music.data.remote.YouTubeId { *; }
-keep class com.resic.music.data.remote.YouTubeSnippet { *; }
-keep class com.resic.music.data.remote.YouTubeThumbnails { *; }
-keep class com.resic.music.data.remote.YouTubeThumbnail { *; }
-keep class com.resic.music.data.remote.YouTubeVideosResponse { *; }
-keep class com.resic.music.data.remote.YouTubeVideoDetailItem { *; }
-keep class com.resic.music.data.remote.YouTubeContentDetails { *; }

# LRCLIB lyrics DTO (LyricsApiService.kt — uses field names without @SerializedName)
-keep class com.resic.music.data.remote.LrcLibRecordDto { *; }

-dontwarn okhttp3.**

# R8 规则（release 用）
# Activity / AppWidgetProvider 的名字在 AndroidManifest 里引用，AGP 会自动保留，这里不用再写。
-keepattributes *Annotation*
-dontwarn **

# 类名重打包成短名，dex 能小一截
-repackageclasses 'p'
-allowaccessmodification

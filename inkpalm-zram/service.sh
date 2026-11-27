#!/system/bin/sh
MODDIR="${0%/*}"
LOG_FILE="$MODDIR/zram.log"

# ZRAM 配置：1GB + LZ4（适合 2GB RAM + RK3566）
ZRAM_DEV="/dev/block/zram0"
ZRAM_SYS="/sys/block/zram0"
ZRAM_SIZE_BYTES=$((1024 * 1024 * 1024))

# 等待系统开机完成
i=0
while [ "$(getprop sys.boot_completed)" != "1" ] && [ "$i" -lt 60 ]; do
  sleep 1
  i=$((i + 1))
done
sleep 2

echo "=== InkPalm ZRAM $(date '+%Y-%m-%d %H:%M:%S') ===" > "$LOG_FILE"

if [ ! -e "$ZRAM_DEV" ] || [ ! -d "$ZRAM_SYS" ]; then
  echo "[ERROR] zram0 not found" >> "$LOG_FILE"
  exit 0
fi

# 若已挂载则先安全卸载并重置
if grep -q "$ZRAM_DEV" /proc/swaps 2>/dev/null; then
  swapoff "$ZRAM_DEV" 2>>"$LOG_FILE"
fi
echo 1 > "$ZRAM_SYS/reset" 2>>"$LOG_FILE"

# 优先选用 lz4 压缩算法
if grep -q "lz4" "$ZRAM_SYS/comp_algorithm" 2>/dev/null; then
  echo lz4 > "$ZRAM_SYS/comp_algorithm" 2>>"$LOG_FILE"
fi

echo "$ZRAM_SIZE_BYTES" > "$ZRAM_SYS/disksize" 2>>"$LOG_FILE"
mkswap "$ZRAM_DEV" >>"$LOG_FILE" 2>&1
swapon "$ZRAM_DEV" >>"$LOG_FILE" 2>&1

# Android 官方 2GB/ZRAM 推荐 VM 参数
echo 100 > /proc/sys/vm/swappiness 2>/dev/null
echo 0 > /proc/sys/vm/page-cluster 2>/dev/null
echo 80 > /proc/sys/vm/vfs_cache_pressure 2>/dev/null

echo "Algorithm: $(cat "$ZRAM_SYS/comp_algorithm" 2>/dev/null)" >> "$LOG_FILE"
echo "Disksize:  $(cat "$ZRAM_SYS/disksize" 2>/dev/null)" >> "$LOG_FILE"
cat /proc/swaps >> "$LOG_FILE" 2>&1
free -m >> "$LOG_FILE" 2>&1

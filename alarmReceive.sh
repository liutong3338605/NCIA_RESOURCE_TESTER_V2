#!/bin/sh
# NCIA Tester V2 - dedicated Linux launcher for real-time alarm receiving (-a)
unset CLASSPATH
BASE="$(cd "$(dirname "$0")" && pwd)"
cd "$BASE" || exit 1

# Files copied from a Windows/NTFS filesystem lose their Unix executable bits.
if [ -d "$BASE/jre/linux/bin" ]; then
  chmod +x "$BASE/jre/linux/bin/"* 2>/dev/null
fi

JRE="$BASE/jre/linux/bin/java"
if [ ! -x "$JRE" ]; then
  echo "[WARN] Bundled Linux JRE not found: $BASE/jre/linux"
  echo "[WARN] Falling back to system java"
  JRE=java
fi

CP="$BASE/config:$BASE/lib/*"

# Runs until Ctrl+C; extra args such as --duration 60 are forwarded.
exec "$JRE" -Xms128M -Xmx1024M \
  "-Djacorb.home=$BASE/JacORB" \
  -Dorg.omg.CORBA.ORBClass=org.jacorb.orb.ORB \
  -Dorg.omg.CORBA.ORBSingletonClass=org.jacorb.orb.ORBSingleton \
  -Dfile.encoding=UTF-8 \
  -Dncia.version=2.0.0 \
  -cp "$CP" com.raisecom.ncia.tester.Main -a "$@"

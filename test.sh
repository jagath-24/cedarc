#!/bin/sh
set -eu
cd "$(dirname "$0")"
mkdir -p build
javac -encoding UTF-8 -d build src/CedarC.java
n=0
for src in tests/cases/*.c; do
 base=${src%.c}
 if [ -f "$base.out" ]; then
   for opt in no yes; do
     flags=""; [ "$opt" = yes ] && flags=--opt
     java -cp build CedarC $flags "$src" >build/actual.out 2>build/actual.err || { echo "FAIL: $src ($opt): compilation/runtime failed"; cat build/actual.err; exit 1; }
     diff -u "$base.out" build/actual.out || { echo "FAIL: $src ($opt) output mismatch"; exit 1; }
     n=$((n+1))
   done
 else
   if java -cp build CedarC "$src" >build/actual.out 2>build/actual.err; then echo "FAIL: $src unexpectedly succeeded"; exit 1; fi
   grep -F -f "$base.err" build/actual.err >/dev/null || { echo "FAIL: $src diagnostic mismatch"; cat build/actual.err; exit 1; }
   n=$((n+1))
 fi
done
echo "PASS: $n golden checks across $(find tests/cases -name '*.c' | wc -l) programs (optimized and unoptimized valid cases)"
# Runtime safety checks: compile succeeds, execution must fail with a useful trap.
check_runtime() {
  name=$1; src=$2; needle=$3
  printf '%s\n' "$src" > build/runtime.c
  if java -cp build CedarC --max-steps 1000 build/runtime.c >build/runtime.out 2>build/runtime.err; then echo "FAIL: runtime case $name unexpectedly succeeded"; exit 1; fi
  grep -F "$needle" build/runtime.err >/dev/null || { echo "FAIL: runtime case $name diagnostic mismatch"; cat build/runtime.err; exit 1; }
}
check_runtime bounds 'int main(){int a[2];print(a[2]);return 0;}' 'out of bounds'
check_runtime divzero 'int main(){print(1/0);return 0;}' 'division by zero'
check_runtime uninitialized 'int main(){int x;print(x);return 0;}' 'uninitialized local'
check_runtime step_limit 'int main(){while(true){}return 0;}' 'step limit exceeded'
echo 'PASS: 4 runtime safety traps'

"""Every SIEGE symbol used by the sources must be declared; see java_symbols.py."""
import subprocess
import sys
from pathlib import Path

CHECK = Path(__file__).with_name("java_symbols.py")
result = subprocess.run([sys.executable, str(CHECK)], capture_output=True, text=True)
assert result.returncode == 0, result.stdout + result.stderr
print(result.stdout.strip())

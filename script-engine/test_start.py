import sys
import traceback
try:
    print("Python path:", sys.executable)
    print("Python version:", sys.version)
    sys.path.insert(0, ".")
    from app.main import app
    print("FastAPI app loaded successfully!")
except Exception as e:
    print("ERROR:", str(e))
    traceback.print_exc()

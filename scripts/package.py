"""Build a clean shareable runtime ZIP; never include saved drafts or reference solutions."""
from pathlib import Path
import zipfile
root=Path(__file__).resolve().parents[1]
out=root/'dist'/'OOP-Practice-Lab.zip';out.parent.mkdir(exist_ok=True)
files=[root/'README.md',root/'setup.md',root/'start.bat',root/'start.sh',root/'.containerignore']
for directory in ['lib','sql-data','src','web','problems','deploy']:files.extend(p for p in (root/directory).rglob('*') if p.is_file() and p.suffix!='.class')
with zipfile.ZipFile(out,'w',zipfile.ZIP_DEFLATED) as z:
    for p in files:z.write(p,'OOP-Practice-Lab/'+p.relative_to(root).as_posix())
print(str(out),out.stat().st_size,'bytes;',len(files),'files')

"""D8 inputs must originate in production sources, never compile/test fixtures."""
import re
import sys
from pathlib import Path


def collect(compiled, sources):
    allowed=set()
    for root in sources:
        for path in root.rglob('*.java'):
            text=path.read_text(encoding='utf-8'); package=re.search(r'(?m)^package\s+([\w.]+)\s*;',text)
            if not package:raise ValueError('Missing source package '+str(path))
            allowed.add(package[1].replace('.','/')+'/'+path.stem)
    result=[]
    for path in sorted(compiled.rglob('*.class')):
        name=path.relative_to(compiled).as_posix()[:-6];outer=name.split('$',1)[0]
        if outer in allowed:result.append(path)
    missing=allowed-{p.relative_to(compiled).as_posix()[:-6] for p in result}
    if missing:raise ValueError('Production source did not compile: '+str(sorted(missing)))
    if not result:raise ValueError('Empty production class list')
    return result


if __name__=='__main__':
    compiled,out,*sources=map(Path,sys.argv[1:]); paths=collect(compiled,sources)
    out.write_text(''.join(str(p)+'\n' for p in paths),encoding='utf-8')
    print('D8 production class inputs:',len(paths),'(test/build fixtures excluded)')

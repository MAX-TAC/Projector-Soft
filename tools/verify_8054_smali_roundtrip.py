"""Require an instruction-exact classes13 round trip after the expected patch."""
import sys
import re
import difflib
from pathlib import Path

DEFAULT_FALSE_FIELDS = {
    'com/android/settingslib/volume/MediaSessions.smali': '.field private static final USE_SERVICE_LABEL:Z',
    'com/android/tv/settings/accessories/BluetoothAccessoryFragment$UnpairConfirmFragment.smali':
        '.field public static isUnpaired:Z',
    'com/android/tv/settings/device/apps/specialaccess/TurnScreenOn.smali':
        '.field private static final DEBUG:Z',
}


def canonical(text):
    """Ignore assembler formatting, method order and symbolic label spelling only.

    Every opcode, register, literal, field, annotation, debug record and call is
    retained. Labels are remapped by definition order within each method; their
    reference graph must remain identical. Quoted strings are never rewritten.
    """
    methods={}
    def method(match):
        code=match[0]
        labels=[]; packed_payload=False
        for value in code.splitlines():
            value=value.strip()
            if value.startswith('.packed-switch '):packed_payload=True
            elif value=='.end packed-switch':packed_payload=False
            elif not packed_payload and re.fullmatch(r':[\w$]+',value):labels.append(value)
        if len(set(labels))!=len(labels):raise ValueError('Duplicate smali label')
        names={name:':label_'+str(i) for i,name in enumerate(labels)}
        def line(value):
            parts=re.split(r'("(?:\\.|[^"\\])*")',value)
            for i in range(0,len(parts),2):
                parts[i]=re.sub(r':[\w$]+',lambda m:names.get(m[0],m[0]),parts[i])
            return ''.join(parts).strip()
        lines=[line(v) for v in code.splitlines() if v.strip()]
        signature=lines[0]
        if signature in methods:raise ValueError('Duplicate smali method')
        methods[signature]='\n'.join(lines)
        return ''
    header=re.sub(r'(?ms)^\.method [^\n]*\n.*?^\.end method$',method,text)
    # Comments such as '# direct methods' are structural output, not DEX metadata.
    header='\n'.join(v.strip() for v in header.splitlines() if v.strip() and not v.lstrip().startswith('#'))
    return header+'\n'+'\n'.join(methods[k] for k in sorted(methods))


def compare(expected, candidate):
    expected_files = {p.relative_to(expected) for p in expected.rglob('*.smali')}
    actual_files = {p.relative_to(candidate) for p in candidate.rglob('*.smali')}
    if expected_files != actual_files:
        raise ValueError('Unexpected round-trip class set delta')
    for relative in sorted(expected_files):
        original = (expected / relative).read_text(encoding='utf-8')
        assembled = (candidate / relative).read_text(encoding='utf-8')
        if canonical(original) == canonical(assembled):
            continue
        field = DEFAULT_FALSE_FIELDS.get(relative.as_posix())
        if field is None or original.count(field + ' = false\n') != 1:
            print(''.join(list(difflib.unified_diff(canonical(original).splitlines(True),
                canonical(assembled).splitlines(True),fromfile='expected/'+relative.as_posix(),
                tofile='assembled/'+relative.as_posix()))[:100]))
            raise ValueError('Unexpected smali round-trip delta: ' + relative.as_posix())
        # A missing encoded static value for a boolean has the same value, false.
        if canonical(original.replace(field + ' = false\n', field + '\n', 1)) != canonical(assembled):
            raise ValueError('Unexpected delta beyond the default boolean: ' + relative.as_posix())
        print('Normalized explicit false to implicit false:', relative.as_posix())


if __name__ == '__main__':
    compare(Path(sys.argv[1]), Path(sys.argv[2]))
    print('PASS smali instructions and class metadata match the expected patch:',sys.argv[1])

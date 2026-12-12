import re, glob, os, sys, shutil

root = next((a for a in sys.argv[1:] if not a.startswith('--')), '.')
apply = '--apply' in sys.argv
files = sorted(glob.glob(os.path.join(root, 'crystal_cn_funcs_*.c')))

body_re = re.compile(r'^static void (body_[0-9a-f]+)\(GBContext\* ctx\) \{')
label_re = re.compile(r'^(loc_[0-9a-f]{4}|pc_[0-9a-f]{4}):')
func_line_re = re.compile(r'^(\s*)func_([0-9a-f]{4})\(ctx\);$')
jump_re = re.compile(r'gbrt_timed_jump\(ctx, 0x([0-9a-f]{4}),\s*\d+\);')

stats = {'goto': 0, 'ret': 0}
files_changed = 0

for path in files:
    text = open(path, encoding='utf-8', errors='replace').read()
    lines = text.split('\n')

    # pass 1: labels per body
    bodies = {}
    body_names = []
    cur = None
    for ln in lines:
        m = body_re.match(ln)
        if m:
            cur = m.group(1)
            bodies[cur] = set()
            body_names.append(cur)
            continue
        m = label_re.match(ln)
        if m and cur:
            bodies[cur].add(m.group(1))

    # pass 2: decide replacements
    out = []
    cur = None
    local_stats = {'goto': 0, 'ret': 0}
    i = 0
    n = len(lines)
    while i < n:
        ln = lines[i]
        m = body_re.match(ln)
        if m:
            cur = m.group(1)
            out.append(ln)
            i += 1
            continue
        if ln.strip() == 'return;' and out:
            mf = func_line_re.match(out[-1])
            if mf:
                indent, addr = mf.group(1), mf.group(2)
                target = None
                # look back over guard lines for the timed_jump
                k = len(out) - 2
                steps = 0
                ok = True
                while k >= 0 and steps < 6:
                    s = out[k].strip()
                    if s == '' or s.startswith('if (gbrt_generated_safepoint') or s.startswith('if (ctx->single_step_mode'):
                        k -= 1
                        steps += 1
                        continue
                    mj = jump_re.search(out[k])
                    if mj:
                        target = mj.group(1)
                    elif 'gb_push16' in s or 'gbrt_timed_call' in s or 'gbrt_timed_rst' in s or 'gbrt_timed_ret' in s:
                        ok = False
                    elif s.startswith('/*'):
                        k -= 1
                        steps += 1
                        continue
                    break
                if ok and target is not None and int(target, 16) == int(addr, 16):
                    labels = bodies.get(cur, set())
                    if ('loc_' + addr) in labels:
                        out[-1] = indent + 'goto loc_' + addr + '; /* direct jump */'
                        local_stats['goto'] += 1
                        i += 1
                        continue
                    elif ('pc_' + addr) in labels:
                        out[-1] = indent + 'goto pc_' + addr + '; /* direct jump */'
                        local_stats['goto'] += 1
                        i += 1
                        continue
                    else:
                        out[-1] = indent + '/* tail jump to 0x' + addr + ': pc set, let dispatcher continue */'
                        local_stats['ret'] += 1
                        out.append(ln)
                        i += 1
                        continue
        out.append(ln)
        i += 1

    new_text = '\n'.join(out)
    if new_text != text:
        files_changed += 1
        stats['goto'] += local_stats['goto']
        stats['ret'] += local_stats['ret']
        if apply:
            open(path, 'w', encoding='utf-8').write(new_text)

print('files changed:', files_changed if apply else '(dry-run)')
print('converted to goto:', stats['goto'])
print('converted to dispatcher return:', stats['ret'])


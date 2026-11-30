import re
lines = open('word_data.sql', encoding='utf-8', errors='replace').read().splitlines()
word_rows = [l for l in lines if re.match(r"^\(\d+,'", l)]
sense_rows = [l for l in lines if re.match(r"^\(\d+,", l) and not re.match(r"^\(\d+,'", l)]
print('word rows:', len(word_rows))
print('sense rows:', len(sense_rows))
type_counts = {}
for l in word_rows:
    m = re.match(r"^\((\d+),'", l)
    wid = m.group(1)
    # type_id is 3rd field: (id,'word',type_id,...
    m2 = re.match(r"^\(\d+,'(?:[^']|'')*',(\d+),", l)
    if not m2:
        m2 = re.match(r"^\(\d+,(\d+),", l)
    if m2:
        t = int(m2.group(1))
        type_counts[t] = type_counts.get(t, 0) + 1
    else:
        print('UNPARSED:', repr(l[:100]))
print('by type:', sorted(type_counts.items()), 'sum:', sum(type_counts.values()))

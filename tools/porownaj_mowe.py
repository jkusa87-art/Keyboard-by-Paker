"""Porównuje modele rozpoznawania mowy (sherpa-onnx) na polskich nagraniach FLEURS (CC BY 4.0)."""
import subprocess, os, tarfile, csv, time, re, sys, resource, urllib.request, wave, glob
import numpy as np, sherpa_onnx, soundfile as sf
H = 'https://huggingface.co/'
def get(u, p):
    if not os.path.exists(p): os.makedirs(os.path.dirname(p) or '.', exist_ok=True); urllib.request.urlretrieve(u, p)
    return p
L = sys.argv[2] if len(sys.argv) > 2 else 'pl_pl'; B = H + f'datasets/google/fleurs/resolve/main/data/{L}/'
get(B + 'test.tsv', 'f/test.tsv'); get(B + 'audio/test.tar.gz', 'f/test.tar.gz'); tarfile.open('f/test.tar.gz').extractall('f')
rows = [r for r in csv.reader(open('f/test.tsv'), delimiter='\t', quoting=csv.QUOTE_NONE)][:60]
R = {'parakeet': ('csukuangfj/sherpa-onnx-nemo-parakeet-tdt-0.6b-v3-int8', ['encoder.int8.onnx', 'decoder.int8.onnx', 'joiner.int8.onnx', 'tokens.txt'])}
for s in ('base', 'small'): R['whisper-' + s] = (f'csukuangfj/sherpa-onnx-whisper-{s}', [f'{s}-encoder.int8.onnx', f'{s}-decoder.int8.onnx', f'{s}-tokens.txt'])
m = sys.argv[1]; repo, files = R[m]; p = [get(f'{H}{repo}/resolve/main/{f}', f'm/{m}/{f}') for f in files]
rev = urllib.request.urlopen(f'{H}api/models/{repo}').read().decode(); print('wersja', re.search(r'"sha":"(\w+)"', rev).group(1))
for f in p: print(f, os.path.getsize(f), subprocess.run(['sha256sum', f], capture_output=True, text=True).stdout.split()[0])
rec = sherpa_onnx.OfflineRecognizer.from_transducer(encoder=p[0], decoder=p[1], joiner=p[2], tokens=p[3], num_threads=4, model_type='nemo_transducer') if m == 'parakeet' else sherpa_onnx.OfflineRecognizer.from_whisper(encoder=p[0], decoder=p[1], tokens=p[2], language=L[:2], num_threads=4)
norm = lambda s: re.sub(r'[^\w ]', ' ', s.lower()).split()
def ed(a, b):
    d = list(range(len(b) + 1))
    for i, x in enumerate(a, 1):
        q, d[0] = d[0], i
        for j, y in enumerate(b, 1): q, d[j] = d[j], min(d[j] + 1, d[j-1] + 1, q + (x != y))
    return d[-1]
E = N = 0; T = D = 0
for r in rows:
    a, sr = sf.read('f/test/' + r[1], dtype='float32'); t = time.time(); s = rec.create_stream(); s.accept_waveform(sr, a); rec.decode_stream(s); T += time.time() - t; D += len(a) / sr
    x, y = norm(r[2]), norm(s.result.text); E += ed(x, y); N += len(x)
print('przykład:', r[2], '→', s.result.text)
print(f'WYNIK {m} {L}: błędnych słów {100*E/N:.1f}%, szybkość {T/D:.2f}× czasu nagrania, pamięć {resource.getrusage(resource.RUSAGE_SELF).ru_maxrss/1e3:.0f} MB')

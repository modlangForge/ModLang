import sys, os, json, re, zipfile, pathlib, shutil
os.environ["OMP_NUM_THREADS"]="2"
os.environ["OPENBLAS_NUM_THREADS"]="1"
import sentencepiece as sp
import ctranslate2 as ct
sys.stdin.reconfigure(encoding="utf-8")
sys.stdout.reconfigure(encoding="utf-8")
root=pathlib.Path(__file__).parent
with zipfile.ZipFile(sys.argv[1]) as z:
    for item in z.infolist():
        name=item.filename.partition("/")[2]
        if name not in {"sentencepiece.model","model/model.bin","model/config.json","model/shared_vocabulary.json","model/shared_vocabulary.txt"}: continue
        dest=root/"data"/name
        dest.parent.mkdir(parents=True,exist_ok=True)
        with z.open(item) as src, dest.open("wb") as out: shutil.copyfileobj(src,out)
tokenizer=sp.SentencePieceProcessor(model_file=str(root/"data/sentencepiece.model"))
engine=ct.Translator(str(root/"data/model"),device="cpu",compute_type="int8",inter_threads=1,intra_threads=2)
special=re.compile(r'\$\([^()\r\n]*\)|\{\{[^{}]*}}|\$?\{[^{}]*}|%(?:\d+\$)?[-+.0 #\d]*[a-zA-Z%]|§.|<[^<>\n]+>|\\(?:u[\da-fA-F]{4}|.)|[\r\n\t]|https?://\S+|\b[a-z0-9_]+:[a-z0-9_./-]+')
def run(rows):
    masks=[]
    def protect(s):
        table={}
        masks.append(table)
        def sub(m):
            n=str(7319+len(table))
            if n in s:return m.group()
            table[n]=m.group()
            return n
        return re.sub(r'%(?:\d+\$)?[-+.0 #\d]*[a-zA-Z%]|\{\d+\}',sub,s)
    rows=[protect(s) for s in rows]
    pieces=[]; todo=[]; bad=set()
    for i,s in enumerate(rows):
        row=[]; start=0; pieces.append(row)
        for m in [*special.finditer(s),None]:
            part=s[start:m.start() if m else None]
            if re.search('[A-Za-z]',part):
                core=part.strip()
                tokens=tokenizer.encode(core,out_type=str)
                if len(tokens)>384: bad.add(i)
                else:
                    todo.append((i,len(row),tokens))
                    row.append(part)
            else:row.append(part)
            if m:row.append(m.group());start=m.end()
    if todo:
        results=engine.translate_batch([t[2] for t in todo],beam_size=3,max_batch_size=8,max_input_length=0,max_decoding_length=512,repetition_penalty=1.03)
        for (i,j,t),r in zip(todo,results):
            original=pieces[i][j]
            value=re.sub(r" +"," ",tokenizer.decode(r.hypotheses[0]).replace("▁"," ")).strip()
            if not value or len(r.hypotheses[0])>=511 or "⁇" in value or re.search(r'(.{4,})\1{3}',value):bad.add(i)
            pieces[i][j]=original.replace(original.strip(),value)
    out=[]
    for i,p in enumerate(pieces):
        text="".join(p)
        for n,marker in masks[i].items():
            if text.count(n)!=1:bad.add(i)
            text=text.replace(n,marker)
        out.append(None if i in bad else text)
    return out
for line in sys.stdin:
    print(json.dumps(run(json.loads(line))),flush=True)



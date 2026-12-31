import pathlib,zipfile
with zipfile.ZipFile('resources/engine.zip','w',zipfile.ZIP_DEFLATED,compresslevel=3) as z:
    for p in pathlib.Path('engine').rglob('*'):
        if p.is_file() and '__pycache__' not in p.parts and p.parts[1] not in ('data','setuptools','pkg_resources','_distutils_hack') and 'tests' not in p.parts and not p.name.endswith(('.pyi','.h','.pxd')):
            z.write(p,p.relative_to('engine'))

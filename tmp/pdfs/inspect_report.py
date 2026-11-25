import sys
from pathlib import Path
sys.stdout.reconfigure(encoding='utf-8')
root = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(root/'tmp/pdf-tools'))
import pymupdf
from PIL import Image, ImageOps, ImageDraw

if len(sys.argv)>1 and sys.argv[1]=='reference':
    pdf=pymupdf.open('C:/Users/abhis/Downloads/main_compact_preview.pdf')
    for i in [0,2]:
        pdf[i].get_pixmap(matrix=pymupdf.Matrix(1,1)).save(str(root/f'tmp/pdfs/reference-{i+1}.png'))
    for i in range(3,len(pdf)):
        print('PAGE',i+1,pdf[i].get_text()[:550])
else:
    path=root/'output/pdf/coffee_with_bro_software_engineering_report.pdf'
    pdf=pymupdf.open(path)
    print('PAGE COUNT',len(pdf))
    assert 10<=len(pdf)<=12
    fulltext='\n'.join(page.get_text() for page in pdf)
    import subprocess
    hashes=subprocess.check_output(['git','log','--format=%h'],cwd=root,text=True).splitlines()
    missing=[h for h in hashes if h not in fulltext]
    print('Missing commit hashes in rendered PDF:', missing)
    assert not missing
    thumbnails=[]
    for i,page in enumerate(pdf):
        text=page.get_text()
        print(i+1,len(text),text[:75].replace('\n',' '))
        for word in page.get_text('words'):
            if word[0]<10 or word[2]>page.rect.width-10 or word[1]<5 or word[3]>page.rect.height-5:
                print('MARGIN WARNING',i+1,word)
        pix=page.get_pixmap(matrix=pymupdf.Matrix(1.2,1.2))
        pix.save(str(root/f'tmp/pdfs/page-{i+1:02}.png'))
        im=Image.frombytes('RGB',[pix.width,pix.height],pix.samples)
        im.thumbnail((300,430))
        tile=Image.new('RGB',(320,460),'#d4d9df');tile.paste(im,((320-im.width)//2,10))
        ImageDraw.Draw(tile).text((12,440),f'Page {i+1}',fill='black')
        thumbnails.append(tile)
    sheet=Image.new('RGB',(1280,460*((len(thumbnails)+3)//4)),'white')
    for i,im in enumerate(thumbnails): sheet.paste(im,((i%4)*320,(i//4)*460))
    sheet.save(root/'tmp/pdfs/contact-sheet.png')

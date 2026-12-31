# Vídeos sintéticos de teste

Apenas quadros de uma cor sólida, sem áudio, personagens, conteúdo externo ou gravações de terceiros. Gerados localmente:

```sh
ffmpeg -f lavfi -i color=c=red:s=480x270:r=10:d=3 -c:v libvpx -b:v 100k -an preview.webm
ffmpeg -f lavfi -i color=c=navy:s=640x360:r=10:d=20 -c:v libvpx -b:v 100k -an movie.webm
```

Incluídos para que os testes do GitHub não dependam da instalação de FFmpeg. Estes arquivos ficam somente em `tests`, não nos assets do APK.

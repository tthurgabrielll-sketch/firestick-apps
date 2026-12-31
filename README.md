# Internet para Fire TV • 1.1 beta

Aplicativo Android independente. Requer API 23+ com WebView instalado, HTTPS e controle direcional. Sem bibliotecas nativas específicas de CPU. A lupa abre o Google. Use as setas até a borda vertical para rolar, OK para clicar e Voltar para fechar vídeo, percorrer histórico e retornar à grade. O aplicativo só sai pela grade. Os destinos são os de assets/sites. Confira o domínio antes de prosseguir, especialmente antes de autenticar ou escanear QR.

## Compilar

Linux, JDK 17, Android SDK Platform 35 e Build Tools 35 no PATH. Exporte ANDROID_JAR apontando para android.jar, KEYSTORE para um PKCS12 de um único assinante e KS_PASS para sua senha. Execute `bash build.sh`. A assinatura original fica fora deste repositório. Para uma instalação independente crie uma chave com keytool.

## Proteções e limites

Shield interpreta apenas regras incondicionais de domínio com prefixo || e sufixo ^, até 45 mil por fonte, sem sintaxe avançada nem exceções contextuais. EasyList, EasyPrivacy e AdGuard Base são baixados no dispositivo ao iniciar se ausentes ou com mais de 24 horas. Há regras locais durante a primeira sincronização. Pode haver falsos positivos. Pop-ups, downloads e permissões de câmera não são liberados. A confirmação de domínio depende dos eventos que o WebView expõe. Safe Browsing depende do provedor. Não há análise visual de QR. Cookies de terceiros desativados podem afetar autenticação. Google pode rejeitar login incorporado.

A reprodução usa o mecanismo HTML5 do sistema. HLS, DASH, DRM, resolução e codecs dependem do site e do WebView. O ajuste do YouTube amplia texto e sugere HD quando a API do player e a rede permitem. O script do quadro principal não controla iframes de terceiros. Não acelera anúncios. O cursor verifica o estado da reprodução sem varrer o DOM. Há duas novas tentativas de conexão por visita, sem repetição de POST.

Ao voltar à grade, registra no log Internet o tamanho em bytes de APK, dados e cache estimados. A partir de 70 MiB solicita limpeza de cache WebView e temporários do app, com intervalo mínimo de 15 minutos. Não apaga cookies nem armazenamento DOM. Cache de código gerenciado pelo sistema pode permanecer.

## Verificações de desenvolvimento

Em 31/12/2026, GET seguindo redirecionamentos chegou a HTTP 200 nos nove destinos. futemax.healthcare levou a futemax.channel, multicanais.im a multicanaishd.ad e multicanaishd.download a multicanaistv.bid. Os dois Pobreflix adicionaram www. Isso não valida conteúdo ou segurança.

Execute `javac -d out/tests src/Shield.java tests/Rules.java` e `java -ea -cp out/tests br.tv.internet.sala.Rules` com os arquivos das três listas como argumentos adicionais. Foram testados os filtros, endereços e caminhos sintéticos de mídia e 100 mil decisões repetidas. Para vídeo use Python com Playwright e FFmpeg, defina CHROME como o executável Chromium e rode `python tests/play.py`. Testado em Chromium com WebM sintético 320×240, ocultação de sobreposição, seletor visível, duplo clique, reprodução, tela cheia, contain, saída e pausa.

Ainda requer validação em Fire TV real de instalação, controles e foco, telas HD a 4K, estabilidade, logins antes e após limpeza, memória, rede, anúncios em sites reais, reprodução adaptativa e tela cheia no WebView.

## Versão 1.1 beta

- Foco determinístico nas quatro direções. A seta para cima na primeira linha chega à lupa. Para baixo na lupa retorna ao atalho logo abaixo.
- Reconhecimento de vídeo que já iniciou antes de a página terminar de carregar e descarte de referência a player removido. Mantém a tela ligada enquanto detecta reprodução.
- Gravação dos cookies fora da thread da interface. Mantido o identificador do aplicativo e o certificado da versão 1.0.

### Testes reproduzíveis

Compile também src/Controls.java e tests/Navigation.java e execute br.tv.internet.sala.Navigation com -ea. Verificados os 100 pares de origem e destino e quatro condições de limpeza por tamanho e tempo.

Rode tests/play.py antes de tests/session.py. No Chromium, foram verificados o reconhecimento de vídeo em andamento, a remoção do elemento e a permanência de cookie e localStorage após limpar o cache HTTP. O teste tests/streams.py gera H.264 1280×720 com FFmpeg e usa hls.js 1.5.18 e dash.js 4.7.4 em uma página local. Ambos passaram com o script do aplicativo e tela cheia. Essas bibliotecas são específicas do teste. O APK utiliza os players dos próprios sites.

Para repetir o teste de dispositivo em um emulador descartável, use o mesmo certificado nos dois pacotes. O aplicativo de teste fica fora do APK distribuído.

```sh
bash build.sh
bash tests/device/build.sh
adb install -r Internet.apk
adb install -r out/qa/qa.apk
adb shell am instrument -w br.tv.internet.qa/.Probe
```

No Android 9 x86 emulado, a primeira execução revelou que Voltar movia o foco para a lupa. A versão corrigida passou na instalação e no teste de instrumentação. O teste percorreu a grade e a lupa por D-pad, abriu o WebView, moveu o cursor e voltou ao atalho selecionado. Uma página local com origem de teste manteve cookie e localStorage após clearCache(true) na mesma sessão. O teste usa um cliente de página controlado. Não verifica login real, cache cheio, histórico remoto ou o desempenho do Fire Stick. A captura tests/landing.png foi obtida no emulador durante a investigação, antes da correção do retorno.

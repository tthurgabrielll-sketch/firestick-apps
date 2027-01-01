# Evidências e limites • Ao Vivo 2.4.0

Os testes do Android utilizaram o pacote de depuração br.navegador.voz.recuperado.teste. O APK de produção tem outro identificador, não é depurável e foi verificado localmente. A análise não substitui um teste com o dispositivo e o controle reais.

## Estáticos e unitários

| Ensaio | Resultado |
|---|---|
| Origem | SHA-256 do APK 230 e certificado v2 validados. O backup fornecido contém um par de chave e certificado compatível com a identidade recuperada. |
| Código Java | 154.307 verificações no conjunto final. Esse número inclui uma iteração por linha da lista e por regra fixa, não representa testes independentes de sites. Foram verificados ordenação, consulta por sufixo, cache, domínios, exceções, formatos de mídia, URLs sensíveis e manifesto. |
| Dados das listas | O índice da lista principal soma 3.038.086 bytes de texto e 616.936 bytes de deslocamentos, 3.655.022 bytes ao todo. Os objetos do processo consomem memória adicional. A correspondência com os arquivos originais foi conferida. |
| Compilação | Gradle 8.9, AGP 8.7.3, JDK 17, SDK 35, minSdk 24, targetSdk 34. A compilação de produção sem assinatura passou pelo zipalign e pela conferência de metadados. |
| Assinatura | O apksig 8.7.3 do Google confirmou v2 e v3 e um único certificado cujo SHA-256 confere com o backup. Conferidos hash do APK, 51 arquivos internos, alinhamento dos itens armazenados, classes DEX e conteúdo dos quatro assets. O processo de assinatura não mudou os bytes internos. |
| Ícone e banner | Recursos conferidos no APK compilado. Ícone de 384 × 384 e banner de 320 × 180. A arte horizontal preferida foi mantida. A apresentação no launcher do Fire OS depende do dispositivo. |

As correções intermediárias incluíram o caminho do SDK, as quebras de linha de mensagens, os tipos de ValueCallback e a constante STATUS_SUCCESSFUL. A compilação posterior foi aprovada.

## Simulação de DOM e navegação

Em Chromium, o teste de grade passou em 960 × 540, 1280 × 720, 1920 × 1080 e 3840 × 2160. Foram exercitados 100 atalhos, lista vazia, nomes com caracteres de HTML, movimento até o último item, botão de adição e modo privado visual. O teste de proteção inspecionou anúncios, falsa solicitação de notificação, iframe, formulário, controles de vídeo, camada transparente e exceções para login e pagamento. As páginas eram locais. Nenhuma conta foi acessada. O teste foi corrigido após uma chamada indevida ao método JSON pelo próprio simulador e repetido com sucesso.

## Android 11 emulado

Os seis testes instrumentados passaram em 14,693 segundos. A imagem tem API 30, x86_64, WebView 83.0.4103.106. A janela foi ajustada para 1280 × 720 a 240 dpi. O emulador usa Android de telefone. A barra de navegação que aparece na captura não pertence ao navegador.

1. Página inicial, setas, foco e acesso ao botão de adição.
2. Alteração da estrutura de atalhos, gravação, recriação da atividade, leitura da nova ordem e remoção. A gravação usou o modelo interno, sem preencher todos os diálogos.
3. Destinos válidos, rejeição de destinos inseguros, configuração da WebView e limites do cursor sob repetição.
4. Saída de uma visualização personalizada simulando tela cheia e retorno ao início sem histórico.
5. Página HTML local com aplicação de CSS e presença de controles de mídia. Entrega de um intent SEARCH de teste.
6. Higienização de nomes de arquivo, persistência da velocidade do cursor e histórico sem query ou fragmento.

Na abertura a frio, o comando am start retornou 763 ms de TotalTime. Uma amostra inicial do processo do app marcou 91.266 KiB de PSS, cerca de 89,1 MiB. A segunda, após navegação pelo menu e 80 eventos direcionais, marcou 79.151 KiB, cerca de 77,3 MiB. O diretório privado mediu 524 KiB nessa fase. Essas medidas não incluem todo o armazenamento da instalação nem todos os processos do renderizador. O primeiro comando de CPU não retornou amostra. Não se infere redução percentual, aquecimento, autonomia ou ausência de vazamentos a partir desses valores.

## Registros no repositório

- [Diagnóstico e extração](https://github.com/tthurgabrielll-sketch/firestick-apps/actions/runs/53186773471)
- [Regressão de filtros](https://github.com/tthurgabrielll-sketch/firestick-apps/actions/runs/53188987104)
- [Simulação em Chromium](https://github.com/tthurgabrielll-sketch/firestick-apps/actions/runs/53188527048)
- [Build de produção](https://github.com/tthurgabrielll-sketch/firestick-apps/actions/runs/53189418606)
- [Instrumentação Android](https://github.com/tthurgabrielll-sketch/firestick-apps/actions/runs/53189418602)
- [Mídia em ambiente local](https://github.com/tthurgabrielll-sketch/firestick-apps/actions/runs/53189972805)

Os registros de teste podem expirar no GitHub. A pasta evidencias contém os resultados textuais principais.


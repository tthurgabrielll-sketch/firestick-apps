# A Cabo — TV ao vivo
Android TV / Fire TV (Android 6.0 ou superior), interface nativa para controle remoto. Identificador com.acabo.tv.

## Uso
Abra no Brasil, escolha Listas para navegar por todos os 5.050 caminhos do snapshot do IPTV-ORG de 30/12/2026 (índices, países, regiões, categorias, idiomas, cidades, subdivisões, fontes e traduções). O catálogo consulta a árvore pública atual para descobrir listas novas. A lista escolhida é obtida sob demanda, com cache isolado e atualização condicional; a rotina periódica de oito horas atualiza o índice, a lista ativa e os índices essenciais quando o sistema permite. Não baixa 5.050 listas a cada execução, nem armazena vídeo. Usa fontes públicas apenas como links; a disponibilidade e autorização de uso dependem de cada provedor. Nenhuma garantia de que toda URL externa funciona ou de acesso a canais pagos.

Ao vivo: use o direcional para escolher uma lista/categoria/canal; OK sintoniza. No player, esquerda/direita muda canal, cima alterna favorito, OK mostra informações/reconecta se a fonte esgotou, Voltar retorna à lista. O player tenta reconectar uma vez e depois tenta as demais fontes da mesma emissora, sem desabilitar segurança TLS. HLS, DASH, MP4/TS e RTSP com Media3. Codec e DRM exigem suporte do aparelho e do provedor; não contorna autenticação ou DRM. Não usa WebView.

## Build
JDK 17, Gradle 8.9, Android SDK 35 e build-tools 35.0.0. Execute `gradle :app:assembleDebug` na pasta A-Cabo, ou use o fluxo GitHub Actions. O debug APK deve ser assinado com chave estável antes de vir a ser distribuído como versão final.
Teste parser sem Android: `javac -d /tmp/acabo-test app/src/main/java/com/acabo/tv/M3u.java tests/M3uTest.java && java -cp /tmp/acabo-test M3uTest`.
O teste adicional aceita o arquivo ZIP original como argumento e analisa os 5.050 arquivos sem acessar seus streams.

Fonte das listas: https://github.com/iptv-org/iptv/tree/gh-pages — snapshot e611e0e303c8ded180d3f7027229cf4443c3fe1b. Licença do diretório original: CC0 conforme o repositório. A lista de caminhos de catálogo não contém mídia.

## 1.2.0
Em tela cheia use ↓ ou Menu para alternar Preencher, Original, Zoom + e Esticar. A escolha é local por canal. Preencher recorta bordas, Zoom + amplia também barras embutidas e Esticar altera proporções. O último canal com imagem volta selecionado ao reabrir a lista. Listas > Extras inclui Free-TV/IPTV e os arquivos streams/br e streams/pt do IPTV-ORG. Pode haver sobreposição. Teste automatizado com vídeo 4:3 sintético de 45 segundos em servidor local temporário.

## 1.3 — Central
O arquivo central/channels.json na branch a-cabo contém a revisão inteira. Aumente revision a cada publicação e preserve todas as alterações ainda desejadas. Cada item de changes usa list (ex. countries/br.m3u), id (tvg-id completo), name, group e url HTTPS. Para ocultar use list, id e hide=true. Para desfazer, remova o item e incremente revision. Não inclua credenciais. A lista ativa recebe as alterações ao recarregar. O player já aberto mantém sua fonte até nova sintonia.
A Central registra a última falha localmente. Consulta o GitHub na abertura (intervalo mínimo de uma hora), a pedido ou na tarefa periódica do Android. O APK precisa ter código maior, pacote idêntico, mesmo certificado e hash publicado. O instalador do sistema controla a confirmação.

### Assinatura
A versão 1.3 usa a chave própria A Cabo. A cópia CMS em apk/acabo.cms é criptografada para o certificado de recuperação. Para futuras versões, em máquina privada recupere o keystore via openssl cms -decrypt -binary -inform PEM -in apk/acabo.cms -recip central/recovery.crt -inkey A-Cabo-recuperacao.pem -out acabo.jks e configure o segredo de Actions ACABO_KEYSTORE_BASE64 com o base64 do keystore. Nunca publique a chave privada nem o keystore. A proteção do backup é o envelope CMS, não a senha padrão do contêiner. O fluxo bloqueia mudanças de certificado. Alterações em central/channels.json independem do segredo.

# TV — SeeYou 0.3.0
Aplicativo Android dedicado ao endereço que o usuário já utiliza (https://seeyou.tube/). Utiliza a interface, canais, categorias e busca existentes no site; não inclui catálogo próprio e não reproduz o design proprietário. Use fontes autorizadas.
- Tela cheia, sem barra adicional. Fonte 115% na TV, foco em alto contraste, rolagem e busca em controles existentes.
- D-pad: esquerda/direita permanecem na barra inferior quando ela estiver selecionada; cima restaura o último elemento de conteúdo. Menu abre o foco da barra existente; segurar Menu abre a voz quando reconhecida pelo sistema, ou busca de texto.
- A lista de elementos é reutilizada; geometria visual é calculada por tecla; o app mantém cache útil, libera cache acima de 75 MB quando possível e recupera a WebView após falha de renderização.
- Recebe intents de busca e encaminha comandos em português aos outros apps. Busca apenas nos controles reais da página, sem API privada; se o campo não estiver disponível, avisa o usuário.
- Bloqueia pop-ups e redes publicitárias conhecidas sem interceptar TLS ou modificar DRM. Não promete bloquear publicidade inserida no fluxo.
## Build
SDK 35, JDK 17, Gradle 8.9. `gradle --no-daemon :tv:assembleRelease`, depois `bash tools/sign.sh tv/build/outputs/apk/release/tv-release-unsigned.apk dist/TV-0.3.0.apk`. Defina FIRETV_KEYSTORE, FIRETV_ALIAS, FIRETV_STOREPASS e FIRETV_KEYPASS (use a mesma chave da versão instalada).
Workflow manual em .github/workflows/tv.yml. O teste de navegação com DOM simulado foi executado; a fixture Chromium e os testes no dispositivo real ainda são necessários. O site pode mudar seu DOM.


## SeeYou 0.4.0 — Central da TV
Recebe intents locais explícitos da Central da TV. A busca existente é utilizada; só tenta abrir um canal se houver um único resultado visível e com nome exato. Não há garantia de sintonização sem testar o site real. Consulte [Central-TV](../Central-TV/README.md).

## SeeYou 0.5.0
Foco por prateleira, retorno da barra inferior, suporte ao menu superior, diálogo de atualização isolado e OK sem clique duplicado. Cache preservado, zoom de texto original, recuperação explícita de erro e busca pelo título do botão. Reprodução e comportamento no Fire Stick físico ainda precisam ser confirmados.

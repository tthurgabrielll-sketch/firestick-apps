# YouTube (SmartTube) — 33.07-firetv.6
Fonte completa da versão anterior do usuário, baseada no SmartTube MIT 33.07 (commit upstream a4e27f4b4b3883a6a0ecb91528cf3b899584708a). Preserve LICENSE e avisos de módulos.
- Pacote estável org.smarttube.stable e banner 16:9 opaco.
- O player padrão solicita 1 s de buffer inicial (antes 1,5 s). Os limites de buffer de recuperação (5 s) e armazenamento à frente são preservados; modo baixo/live mantém 1,5 s. LiveStartBuffer ajusta a reprodução ao vivo. Não se mediu desempenho no aparelho.
- Recebe ACTION_SEARCH e MEDIA_PLAY_FROM_SEARCH sem URI; normaliza para o fluxo nativo youtube://search, inclusive modo play quando pedido. Preserva as opções de qualidade e codecs existentes.
- A integração Amazon Bridge já existente no SmartTube continua disponível. A Alexa do sistema pode mapear "YouTube" ao app oficial da Amazon; a ponte pode exigir desinstalar o YouTube oficial e não funciona em todo Fire TV. Instalar somente se o usuário optar, seguindo as configurações do SmartTube; não há garantia de comandos globais.
## Build
Instale Gradle 7.5 oficial (o JAR do wrapper não incluído não deve ser buscado em origem não confiável), JDK 11/17 compatível com o AGP do projeto, Android SDK compile 34, build-tools 30.0.3 e NDK 21.0.6113669. Execute na raiz:
`gradle --no-daemon :smarttubetv:assembleStstableRelease`.
Os APKs por ABI e universal ficam em smarttubetv/build/outputs/apk. Priorize arm64-v8a se o sistema expõe a ABI, caso contrário armeabi-v7a/universal. Assine com a mesma chave privada da versão instalada; não publique chave privada nem use atualizador upstream para APK assinado por outra chave. Workflows upstream guardados como referência em ci-upstream-disabled, não ativados automaticamente. Nenhum APK foi compilado nesta revisão.


## Fire TV / Alexa
O manifest declara a permissão oficial de MediaSession da Amazon. Durante a reprodução, a sessão existente do ExoPlayer permanece ativa em Fire TV mesmo se as notificações estiverem desativadas. Os callbacks existentes de play, pause, seek e fila são preservados. Em outros dispositivos a preferência de notificações permanece. A abertura por nome e busca global continuam dependentes da resolução do Fire OS; testar com o app aberto e um vídeo em reprodução. Não foi realizado teste físico nesta revisão.


Central da TV: recebe com.firetv.central.OPEN com query e verbo play/open/search, convertendo para a busca/reprodução interna. Requer a skill e relay configurados; não intercepta comandos globais.

## Busca por voz no Fire OS
Tenta reconhecimento de voz nativo e a atividade Android de reconhecimento quando disponível; se o sistema não oferecer esses serviços, retorna para busca por texto e indica a alternativa de vincular o celular. Isso não captura o microfone reservado à Alexa nem altera o roteamento de comandos do Fire OS.

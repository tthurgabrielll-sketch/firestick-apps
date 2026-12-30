# YouTube (SmartTube) — 33.07-firetv.3
Fonte completa da versão anterior do usuário, baseada no SmartTube MIT 33.07 (commit upstream a4e27f4b4b3883a6a0ecb91528cf3b899584708a). Preserve LICENSE e avisos de módulos.
- Pacote estável org.smarttube.stable e banner 16:9 opaco.
- O player padrão solicita 1 s de buffer inicial (antes 1,5 s). Os limites de buffer de recuperação (5 s) e armazenamento à frente são preservados; modo baixo/live mantém 1,5 s. LiveStartBuffer ajusta a reprodução ao vivo. Não se mediu desempenho no aparelho.
- Recebe ACTION_SEARCH e MEDIA_PLAY_FROM_SEARCH sem URI; normaliza para o fluxo nativo youtube://search, inclusive modo play quando pedido. Preserva as opções de qualidade e codecs existentes.
- A integração Amazon Bridge já existente no SmartTube continua disponível. A Alexa do sistema pode mapear "YouTube" ao app oficial da Amazon; a ponte pode exigir desinstalar o YouTube oficial e não funciona em todo Fire TV. Instalar somente se o usuário optar, seguindo as configurações do SmartTube; não há garantia de comandos globais.
## Build
Instale Gradle 7.5 oficial (o JAR do wrapper não incluído não deve ser buscado em origem não confiável), JDK 11/17 compatível com o AGP do projeto, Android SDK compile 34, build-tools 30.0.3 e NDK 21.0.6113669. Execute na raiz:
`gradle --no-daemon :smarttubetv:assembleStstableRelease`.
Os APKs por ABI e universal ficam em smarttubetv/build/outputs/apk. Priorize arm64-v8a se o sistema expõe a ABI, caso contrário armeabi-v7a/universal. Assine com a mesma chave privada da versão instalada; não publique chave privada nem use atualizador upstream para APK assinado por outra chave. Workflows upstream guardados como referência em ci-upstream-disabled, não ativados automaticamente. Nenhum APK foi compilado nesta revisão.


## Revisão 33.07-firetv.4 (candidata)
- Acesso ao login/gerenciamento da conta por um único clique no perfil; autenticação por código/QR via fluxo original do SmartTube. Não copia sessões, senhas ou tokens do YouTube oficial. O usuário deve entrar na própria conta no aparelho.
- Feed mantém a ordenação de recomendações recebida da conta e Shorts com cartões verticais; menu inicial padrão prioriza Início, Shorts, Inscrições, Histórico e Playlists. Preferências existentes não são sobrescritas. Aparência própria em grafite/verde-azulado, sem reproduzir exatamente a interface proprietária do YouTube.
- Microfone dedicado ao lado da lupa, navegável por D-pad; reconhecimento final envia a pesquisa. Se o reconhecedor do sistema não existir, tenta o intent Android de reconhecimento de fala. Sem serviço compatível, informa a indisponibilidade e permite digitar; Alexa física depende do Fire OS. Mantém ponte Amazon original e permissões existentes. Nenhum áudio é enviado a novo serviço pelo overlay.
- Preserva motor de anúncios e SponsorBlock existentes, buffers já ajustados e qualidade compatível com codificação/hardware; não força 4K em aparelhos incompatíveis. Evita pesquisas completas durante texto parcial (reduz solicitações duplicadas).
- Compilação/instalação, login com conta real, feed personalizado, navegação, anúncios, reprodução e voz ainda precisam ser validados. Não publicar APK como versão definitiva sem testes e assinatura compatível.

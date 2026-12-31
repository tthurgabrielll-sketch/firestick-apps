# SeeYou 1.7.0 e SeeYou Ao Vivo 1.0.1 (independentes)

Revisão Ao Vivo 1.0.1: inicialização protegida da WebView e extensões Chromium opcionais; recuperação nativa e acesso à Central em caso de falha do renderizador, sem ciclos de reinício. Celulares com toque mantêm o viewport responsivo e a rolagem nativa, sem foco automático do controle remoto. Menu de atualização por toque e processamento inicial escalonado. A causa exata no dispositivo físico depende do log de falha; testes offline não validam os canais reais.

Revisão 13: seleção de títulos abre o link real para o player quando fornecido pela página; sem URL própria, o painel existente vira uma vista de detalhes em tela inteira, sem iniciar mídia antes da escolha. Séries abrem a lista de episódios pelo controle existente quando disponível. O retorno ao catálogo preserva o título e a rolagem. Ícones RGB opacos quadrados por densidade e banners 16:9 com nome.

Variante Ao Vivo 1.0.0: pacote `br.com.seeyou.aovivo` (instalado lado a lado, sem substituir `br.com.seeyou.webtv`). Usa apenas a aba ao vivo da mesma página, aciona o controle real Ao vivo na primeira abertura e memoriza a rota observada para abrir diretamente nas próximas vezes. Abas de catálogo são ocultadas; busca, configurações, conta e guia permanecem. Reduz animações/efeitos da lista e adía o carregamento de imagens fora da tela. A rolagem acelerada e a tela cheia usam o mesmo código testado. Não copia, extrai ou redistribui canais, nem inventa uma API de catálogo. A conexão e o DOM remoto continuam determinando funcionamento e desempenho; teste com canais autorizados no Fire Stick físico pendente.

Build normal: `gradle :app:assembleRelease`. Build Ao Vivo: `gradle -PseeYouLive=true :app:assembleRelease`. A Central consulta automaticamente `seeyou-ao-vivo/tv-update.json` para o pacote Ao Vivo e `seeyou-web-tv-v1/tv-update.json` para o pacote principal. Cada APK tem versão, manifesto e assinatura verificados separadamente.

Revisão 12: sessão de reprodução contínua (novos episódios e players recriados), reconhecimento de controles de episódios, saída manual respeitada até a troca de mídia, rolagem por pressão mantida independente da taxa de repetição do controle, índice local de canais e rolagem do painel pelo ponteiro. 19 novos cenários de regressão.

Revisão 11: recuperação do foco e seleção lógica, aceleração de rolagem ao segurar a seta, navegação entre grade e player, seleção explícita de filme/episódio/canal, distinção de prévias, tela cheia automática, recuperação de erro e melhorias no ponteiro. Sem nova barra permanente. Validação física do Fire TV e catálogo remoto pendente.

Cliente WebView **não oficial** para Android/Fire OS. Abre https://seeyou.tube/ ao vivo, sem baixar ou replicar o catálogo, sem redesenhar a interface da página, sem copiar logotipo e sem integrar fontes de mídia. Use apenas conteúdos cujo acesso esteja autorizado.

## Fire TV
- Uma única WebView em paisagem, sem barra inferior, barra de endereço, abas ou controles permanentes adicionais.
- A página mantém seu menu superior e interface web; em telas estreitas solicita viewport CSS de 1280 px com ajuste à largura. Os layouts e rotas são mantidos pelo site.
- Controle: setas selecionam os elementos visíveis e avançam em fileiras, OK usa Enter do navegador, Voltar fecha tela cheia, tenta fechar diálogos acessíveis e navega no histórico. Menu do controle abre painel opcional de cache/filtros.
- Reprodução via WebView e tela cheia nativa; sem reencodificar/descarregar mídia, acelerar anúncios, alterar fontes ou trapacear DRM/autenticação. O site, a conexão e o WebView do dispositivo determinam compatibilidade.
- O filtro local bloqueia redes reconhecidas, pop-ups, esquemas perigosos e saídas do site. Listas comunitárias HaGeZi Multi NORMAL e Pop-Up Ads são atualizadas em segundo plano; mídia identificada na lista geral não é liberada se também estiver na lista estrita ou for marcada como anúncio. Alguns anúncios podem escapar, e pop-ups de autenticação/players externos podem não funcionar.
- Cookie e DOM storage locais, sem exportar dados; cache padrão, sem downloads. Medição de APK + dados privados a cada 25 s, pelo sistema quando disponível; fallback por arquivos. Ao atingir 70 MiB limpa o cache num momento seguro, preservando cookies, DOM storage, login e preferências. Não é uma quota rígida do Android. Uma transmissão ativa, dados persistentes ou estimativas podem ultrapassar o limite temporariamente.
- Nenhuma dependência nativa específica de arquitetura; APK para Fire OS baseado em Android (não Vega OS). API 22+.
- Assine apenas com o certificado da Central Fire TV 2.
- O catálogo abre os detalhes. Ações explícitas Assistir, reproduzir, escolher um episódio ou confirmar um canal preparam a tela cheia automática; prévias identificadas não são selecionadas. O botão Episódios continua disponível para navegar. Pressione Menu por 650 ms ou use Menu → Tela cheia para alternar manualmente. Menu → Ponteiro permite mover com as setas e clicar com OK, inclusive em players externos. Voltar desliga o ponteiro.
- Em Ao vivo, use cima e baixo para percorrer uma coluna, esquerda para categorias e direita para retornar ao canal. OK confirma a escolha; Voltar sai da tela cheia e recupera a seleção quando ainda disponível. Segurar a seta inicia rolagem contínua acelerada, soltá-la para imediatamente. Toque simples avança um canal. O ponteiro também rola quando mantido perto da borda da coluna. O aviso Canais em Manutenção é dispensado pelo botão Entendi. A disponibilidade dos canais depende do fornecedor.

## Testes
`javac -d /tmp/t app/src/main/java/br/com/seeyou/webtv/{Protection,RemoteRuleSet,CommunityIndex,MediaRequestPolicy,WebPolicy,StoragePolicy}.java tests/WebPolicyTest.java`
`java -cp /tmp/t br.com.seeyou.webtv.WebPolicyTest`
`CHROMIUM_PATH=/usr/bin/chromium node tests/navigation.test.cjs`
Os testes Chromium usam um catálogo próprio local, teclado real, rolagem, foco, modal e anúncio identificado. Não reproduzem conteúdo de terceiros. Teste no Fire Stick físico e reprodução real do site dependem da instalação do usuário.

### 1.0.1
Aumentos localizados: títulos de seção de 16 para 18 px, subtítulos e metadados do catálogo de 12 para 14 px, miniaturas de 10 para 12 px. Menu superior e título principal mantidos. Barra de rolagem azul semitransparente no documento e carrosséis. Sem zoom global nem nova barra de navegação.

### Regressão complementar — versão 11
Com Python + Playwright e Chromium instalados, execute `CHROMIUM_PATH=/caminho/para/chromium bash tests/regression/run.sh`. São 67 cenários adicionais (33 da revisão 11, 19 da revisão 12 e 15 da revisão 13), com vídeos de cor gerados localmente de 3 s e 20 s, catálogo sintético e rede externa abortada. O conjunto anterior cobre 50 verificações. O desempenho real depende do Fire OS, rede, servidor e WebView. O atualizador exige a mesma chave da versão distribuída; nenhuma atualização é promovida antes de verificar assinatura.

# A Cabo 2.6.0 para Fire TV e Android

O app abre em **Ao vivo** e começa a sintonizar no primeiro canal disponível. A ordem inicial privilegia Globo SP, RJ e MG, Globo nacional, SporTV, SBT, Record, Band e demais favoritos encontrados. O catálogo de filmes e séries entra sob demanda.

## Controle remoto

- OK inicia a prévia. Outro toque no mesmo canal abre a tela cheia. Segure OK na grade para mudar os favoritos.
- Na grade, esquerda abre a navegação lateral, direita leva ao botão de tela cheia e avançar ou retroceder pula uma página. Menu abre o diagnóstico.
- Em tela cheia, esquerda e direita trocam de canal, cima muda os favoritos e baixo alterna o enquadramento. Voltar retorna à grade com o canal selecionado. Com filtro ou busca ativos, Voltar limpa os filtros antes de fechar a prévia.
- Em Perfil, use Diagnóstico de canais para rever fontes suspensas ou ver apenas emissoras com imagem confirmada no aparelho. Qualidade de vídeo permite limitar a resolução de transmissões adaptativas. A configuração inicial prioriza Full HD.
- Perfil também permite atualizar o catálogo, ver as listas individuais, instalar atualizações da Central e consultar o guia pela tela ao vivo.

## Revisão de 2 de janeiro de 2027

A revisão partiu do código 2.5.2, com a versão 2.5.0 distribuída pela Central. São 23 listas configuradas, 17 das quais participam da grade ao vivo. As listas de TV aberta Brasil, BR-esportes, BR-abertos, Brasil e esportes do IPTV-org já existiam. Entraram AlanDlon e uma seleção de quatro fontes TBlack com manifestos HLS válidos. A TBlack integral continua na consulta manual.

No conjunto baixado para a revisão, a grade anterior reuniu 21.392 entradas. A atual reuniu 8.512 canais e 12.990 fontes, sem garantia de reprodução de todas as entradas. Foram encontrados 5.229 itens em grupos de rádio. A revisão trata sufixos de país antes de @HD e @SD, respeita metadados explícitos em português, inglês e espanhol, mantém afiliadas separadas e agrupa variações de resolução e números de fonte. A língua do áudio pode divergir dos metadados. Filmes e episódios preservam seus filtros próprios. Os números variam com as mudanças nas listas remotas.

A amostragem consultou 559 endereços distintos, com prioridade para o Brasil e uma seleção de esportes. Em 253, a leitura chegou a um manifesto de mídia com segmentos. Dos 47 endereços com teste adicional de vídeo, 44 produziram pelo menos um quadro com FFmpeg, incluindo opções de Globo SP, SBT Nacional, Record, TV Brasil, Cultura e X Sports. O teste de vídeo usou amostras curtas sem áudio e não mede estabilidade prolongada. Os testes externos não cobrem a grade inteira, em particular as listas com credenciais embutidas. Use somente fontes autorizadas.

Foram retirados da grade automática quatro endereços com falha repetida. Três retornaram HTTP 404 e um devolveu uma página HTML. O filtro vale pelo endereço exato, preservando alternativas e substituições. As fontes com amostra positiva ganham preferência inicial. Apenas o aparelho marca um canal como confirmado após decodificar a primeira imagem. Restrições regionais, autenticação, limite de acessos e falhas de rede não demonstram que um canal encerrou suas atividades.

## Reprodução e diagnóstico

- Um player por vez. A seleção considera histórico recente, HLS reconhecido, amostras de vídeo, resposta do servidor e preferência da lista. Tenta servidores diferentes antes de insistir em outras versões do mesmo servidor dentro de cada faixa de prioridade.
- A perda de imagem após uma sessão longa renova o prazo de busca. Se houver só uma fonte e a queda for transitória, há uma nova tentativa. Sem internet, a prévia aguarda o retorno da conexão. A abertura automática limita as tentativas para não travar em uma estação.
- No diagnóstico em segundo plano, duas tarefas leem no máximo 4 KiB do início de uma lista anunciada como HLS. Em fontes diretas o app usa HEAD e confere ausências com GET. Uma página HTML precisa se repetir. Falhas de reprodução temporárias suspendem só o endereço com espera progressiva. Ausência confirmada ou acesso recusado no player suspendem o endereço por seis horas. Todas as opções suspensas ocultam o canal, sem apagar favoritos. O aparelho não contorna restrições de serviço.
- A atualização de índice usa cópias separadas por lista, agrupa mudanças em sequência e evita copiar metadados de títulos únicos desnecessariamente. O cache da versão anterior é reconstruído, preservando preferências e progresso.
- A Central usa a branch a-cabo-2. Pacote com.acabo.tv, versionCode 18, minSdk 23. A compilação de publicação é assinada pela Central após testes. Nunca distribua um APK de depuração como atualização.

## Testes

O fluxo A Cabo - APK compila os testes Java em tests, gera APKs de teste e publicação e executa playback.sh e catalog-ui.sh no emulador Android 9. Os vídeos sintéticos verificam o player e as transições. Não simulam a rede local nem o controle físico de um Fire TV Stick.

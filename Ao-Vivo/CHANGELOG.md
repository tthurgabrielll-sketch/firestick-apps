# Ao Vivo 2.4.0 • código 240

Versão de 1º de janeiro de 2027 baseada no Navegador Voz 2.3 beta. Para quem usa a beta original, a instalação é separada. Quem já usa o pacote recuperado com a mesma assinatura deve conferir se a versão instalada é anterior a 240.

## Mudanças principais

- Nome Ao Vivo, ícone quadrado e banner horizontal com bola à esquerda e nome à direita.
- Tela inicial preservada com mais espaço para atalhos personalizados, edição de nome e endereço, inclusão da página aberta, ordenação, remoção, restauração confirmada e ícones a partir da navegação.
- Índice compacto de domínios, cache limitado, separação entre requisição bloqueada e desvio, filtros de caminho, proteção cosmética e assinaturas opcionais. As consultas à lista principal usam o manifesto da Central quando disponível.
- Menos verificações repetidas de página. O navegador deixa o player escolher imagem, formato e buffer. Tentativa limitada de recuperação de erro de rede em mídia direta elegível. O script não força a posição final de vídeos.
- Teclas de mídia, busca e comandos brasileiros condicionados aos recursos do sistema. O cursor tem movimento inicial menor, aceleração e rolagem horizontal. O usuário pode alternar para foco nativo.
- Voltar retorna ao início quando o histórico acaba. Limpeza de tela cheia e descarte de WebView quando o renderizador falha. A restauração segura oferece reabrir uma página elegível.
- Gerenciamento de Downloads, verificação de integridade e instalador com confirmação. A navegação privada limita persistência e solicita perfil separado.
- Painel de diagnóstico, meta ajustável de cache e espaço, consulta de versões e validação de atualizações no próprio app.

## Limites conhecidos

O acesso a canais de mídia, login, codecs, DRM, resolução 4K, ativação por voz e retomada de downloads depende do dispositivo e do serviço. As regras opcionais usam um subconjunto da sintaxe de domínio. A reprodução em segundo plano e a VPN local não foram habilitadas. O app não substitui a segurança do sistema.


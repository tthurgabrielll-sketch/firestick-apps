# Central Fire TV 2

A assinatura permanente de A Cabo, SeeYou e YouTube universal é a da release [central-tv-2-final](https://github.com/tthurgabrielll-sketch/firestick-apps/releases/tag/central-tv-2-final). A migração da primeira Central exige salvar dados locais e reinstalar cada app uma vez. Preserve esta identidade nas próximas atualizações.

SHA-256 do certificado `1e16867af0af2586b8c405778ec04e6bdd8faa54ba0fc33c864bfe5a7c7dd4fd`. Nunca gere outra chave nem modifique esse valor para contornar falhas. A cópia criptografada é nova.cms do commit `a1adf5814448abee9c30b3c1d85493afeb717b92`. Não publique o arquivo privado de recuperação, nem o envie por chat.

## Ativação pelo proprietário

Em Settings → Environments → central-firetv limite os deployments à branch main. Em Environment secrets, defina CENTRAL_RECOVERY_PEM com o conteúdo integral de recuperacao.pem do backup privado da Central 2. Proteja main e revise mudanças nos fluxos. Não use segredos em builds de terceiros.

## Próximas atualizações

Aumente versionCode e envie mudanças ao projeto correspondente. A Cabo usa a-cabo (base 9), SeeYou usa seeyou-web-tv-v1 (base 7), YouTube usa youtube-central-tv (base 2505). O fluxo central-sign.yml executa em main após um build bem-sucedido por push. A assinatura é conferida antes da publicação. Não repita a migração central-ativar.yml. Para repetir uma assinatura, use Actions → Central - assinar e publicar → Run workflow em main com a branch e o ID da execução original, se o commit ainda for o atual.

Internet usa a branch `internet-fire-tv`, pacote `com.firetv.internet`, manifesto `tv-update.json` e release assinada `central-internet-N/Internet-N.apk`. A atualização é verificada no próprio navegador. A mesma chave e os mesmos controles de origem são obrigatórios.

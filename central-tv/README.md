# Atualizações da Central Fire TV

A Cabo, SeeYou e YouTube universal usam o mesmo certificado da release central-tv-1. Nunca gere uma nova chave para atualizar estes apps. Impressão SHA-256 do certificado original `bc6eba6a7f585c618a314fe0f47573bbf64d1f70b9a1aac2bc83b1c856af57ba`.

No GitHub, em Settings → Environments, configure central-firetv com acesso de implantação limitado à branch main. Cadastre como segredo CENTRAL_RECOVERY_PEM a chave privada PEM correspondente a central-public.crt da branch central-apks-20261231. O arquivo central-backup.cms contém a cópia criptografada do certificado de assinatura e de sua chave. Nunca coloque material privado no código, em conversas ou nos logs. Proteja main e revise mudanças no fluxo e no script.

Para publicar compilações anteriores à automação, abra Actions → Central - assinar e publicar → Run workflow em main. Selecione a branch do aplicativo e informe o ID da execução bem-sucedida, por exemplo a-cabo 52988362369 ou seeyou-web-tv-v1 52988123070, enquanto forem as versões atuais. Para novas versões aumente versionCode e envie as mudanças à branch do app. O fluxo central aguarda a compilação bem-sucedida por push e confere a origem e a versão. O YouTube usa o APK universal em youtube-central-tv. A publicação depende de permissão de escrita do GITHUB_TOKEN.

Se a assinatura falhar, preserve a instalação anterior. Verifique o segredo e a execução no Actions. Não altere a impressão digital para contornar falhas.

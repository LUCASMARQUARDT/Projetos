# CarTV

Reproduz o YouTube (com a sua conta Premium, via o site oficial) na tela do Android Auto
**apenas com o carro estacionado**, para uso do banco de trás.

## Como funciona
- O app se declara um app de navegação do Android Auto para receber uma `Surface` e desenha nela um `WebView`
  (via `VirtualDisplay` + `Presentation`). Toques e rolagem da tela do carro são repassados ao WebView.
- Login: na tela do celular, entre na conta Google. Os cookies são compartilhados com o player do carro.
- Trava de segurança (`ParkingMonitor`): o vídeo só roda com a caixa "carro estacionado" marcada **e**
  GPS (e velocidade do carro, se disponível) ~0. Acima de 3 km/h o vídeo pausa e a tela escurece.

## Segundo plano
`PlaybackService` (serviço em primeiro plano + `MediaSession`) mantém o vídeo tocando com a tela bloqueada e mostra
na notificação e na tela de bloqueio: anterior, pausar/tocar, próximo e fechar. O WebView vive no processo, não na tela,
e um script impede o site de pausar quando a página fica oculta. Aceite a permissão de notificações no primeiro uso
e, se o Android matar o app, desative a otimização de bateria para ele.

## Miniatura (picture-in-picture)
Com um vídeo tocando no celular, ao ir para a tela inicial o vídeo vira uma janelinha flutuante (anterior, pausar, próximo).
Se o carro está conectado, o vídeo do carro segue independente: o do celular é pausado ao enviar ao carro, e o player do carro
não é afetado pelo app ir para segundo plano.

## Downloads
O download offline do YouTube Premium é protegido por DRM e só existe no app oficial; este app não copia streams.
Se o próprio site oferecer um arquivo para baixar, ele é baixado como em um navegador (pasta Downloads).

## Aparecer no Android Auto (apps de fora da Play Store)
O Android Auto esconde apps instalados por APK. Para o CarTV aparecer na central:
1. Celular: Configurações > Android Auto > role até "Versão" e toque 10 vezes > confirme.
2. Menu ⋮ (canto superior) > Configurações do desenvolvedor > ligue **Fontes desconhecidas**.
3. Desconecte e reconecte o celular ao carro. Aparecem dois ícones: **CarTV Vídeo** (tela do carro) e **CarTV Áudio** (player de mídia).

## Como usar no carro
- **CarTV Áudio** (igual ao YouTube Music): navegue por Início, Inscrições e Histórico, use a busca da central ou diga "tocar ... no CarTV". O vídeo escolhido começa a tocar.
- **CarTV Vídeo:** abra para ver na tela do carro o mesmo vídeo, do ponto em que estava. O vídeo só é mostrado se a trava permitir (Configurações no celular).
- As listas e a busca leem as páginas do YouTube na conta logada no app; se o site mudar, a lista pode vir vazia.

## Diagnóstico
No celular: botão ⋮ do app > **Diagnóstico do carro**. Mostra a versão do Android e do Android Auto, quem instalou o app,
e o que aconteceu no carro (serviço iniciado, superfície recebida, tela virtual, página carregada, toques, erros).
Toque em **Copiar** e cole na conversa.

## Por que o CarTV Vídeo pode não aparecer
Segundo a documentação de projetos que contornam isso (UnknownAuto), o Android Auto só executa apps feitos com a
Car App Library se o Android registrar que o app foi instalado pela Google Play; a opção "Fontes desconhecidas" não muda isso.
O Diagnóstico mostra o campo "Instalado por". Se não for `com.android.vending`, esse é o motivo.

## O que a documentação oficial diz (developer.android.com/training/cars)
- Nenhuma categoria permite vídeo no Android Auto; "Media" não inclui vídeo. A categoria Vídeo é só do Android Automotive OS, e no Android Auto está em beta para parceiros.
- A opção de desenvolvedor "Fontes desconhecidas" vale para apps de **mídia**, notificações e apps estacionados, mas **não** para apps da Car App Library (o CarTV Vídeo).
- Android 15+ pode rodar apps estacionados direto na central (Activity com CAR_LAUNCHER); hoje só Jogos é suportado. O `CarActivity` é um experimento: o Diagnóstico mostra se a central chega a abri-la.

## Trava de estacionamento: removida
Por decisão do dono do app, a trava foi removida: o vídeo roda o tempo todo. A responsabilidade pelo uso é do usuário.

## Caminho do CarStream (projeção do Android Auto)
`ProjectionService` usa o SDK antigo de projeção (o mesmo do CarStream) e abre o YouTube direto na central.
O README do CarStream diz que o Google bloqueou esse tipo de app em 2018, e o AAAD o instala com a marca de Play Store;
pode parar de funcionar a qualquer atualização do Android Auto. Uso pessoal, não publicar.

## Compilar localmente
Rode `bash CarTV/prepare-sdk.sh` antes do `gradle assembleDebug` (baixa o SDK de projeção e corrige o ids.xml dele).

## Instalar
1. Baixe `CarTV.apk` em Releases (gerado pelo workflow) e instale no celular.
2. Android Auto > toque 10x em "Versão" > menu ⋮ > Configurações do desenvolvedor > ative **Fontes desconhecidas**.
3. O app aparece entre os apps de navegação do Android Auto.

## Limites
- Não é distribuível na Play Store (a política do Android Auto não permite vídeo): só sideload.
- Não foi compilado/testado em dispositivo ainda; o suporte a `Surface` por apps não-navegação varia com a versão do Android Auto.
- O Google pode mudar o bloqueio de login em WebView.

## Modo banco de trás
Vem **ligado por padrão**: o vídeo roda sem a trava de estacionado. Para reativar a trava, desligue a opção em
Configurações no celular (a escolha fica salva). Com o modo desligado, valem a caixa "carro estacionado" e o GPS.

# Chess AI Overlay

Aplicativo Android experimental para abrir um app de xadrez e exibir controles flutuantes sobre outros aplicativos.

## O que já funciona
- Lista de aplicativos instalados que podem ser abertos.
- Solicitação da permissão Android para aparecer sobre outros apps.
- Bolha flutuante arrastável.
- Menu flutuante com ações e notificações.
- GitHub Actions para gerar um APK de depuração.

## Ainda não implementado
Esta primeira base **não reconhece peças nem calcula melhores jogadas**. Captura de tela com autorização do Android, recorte do tabuleiro, reconhecimento das peças, edição da posição, motor de xadrez e setas animadas serão etapas seguintes. Os botões do menu avisam quando a função ainda não está disponível.

## Gerar APK
Abra a aba **Actions**, selecione **Build Android APK** e execute **Run workflow**. Quando terminar, abra a execução e baixe o artefato `chess-ai-overlay-debug`.

Requer Android 8.0 ou superior. O Android exige autorização explícita para sobreposição.

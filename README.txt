CORINTHIANS - NAVEGADOR PARA ANDROID
====================================

COMO GERAR O APK
1. Instale o Android Studio (gratuito): https://developer.android.com/studio
2. Abra o Android Studio > File > Open > escolha esta pasta (Corinthians-Android).
3. Espere o "Gradle sync" terminar (precisa de internet, na primeira vez demora).
   Se pedir para instalar o Android SDK 34, aceite.
4. Menu: Build > Build Bundle(s) / APK(s) > Build APK(s).
5. Quando terminar, clique em "locate". O arquivo fica em:
   app/build/outputs/apk/debug/app-debug.apk

COMO INSTALAR NO CELULAR
- Mande o app-debug.apk para o celular (cabo, Drive, WhatsApp...).
- Abra o arquivo e permita "instalar de fontes desconhecidas" quando o Android pedir.
- Ou ligue o celular no PC com a "Depuração USB" ativada e clique no botão
  verde Run (play) do Android Studio.

O QUE TEM
- Pagina inicial com o seu papel de parede, pesquisa no Google e favoritos
  (nome + URL) com capa de badge. O + adiciona, o X remove.
- Bloqueador de anuncios (lista DOMINIOS_BLOQUEADOS no MainActivity.kt).
- Botao de e-mail: abre o Outlook/Hotmail dentro do app (a sessao fica salva
  no aparelho).
- Tradutor de pagina (botao do globo): traduz o site aberto para varios idiomas.
- Abas: botao + abre nova aba; o quadradinho com o numero lista as abas, troca e fecha.
  Links que abrem em nova janela viram nova aba. O botao voltar do celular fecha a aba
  quando nao ha mais para onde voltar.
- Downloads pelo gerenciador do Android (botao seta para baixo abre a lista).
- Requer Android 10 ou mais novo.


GERAR O APK SEM ANDROID STUDIO (pelo GitHub, de graca)
1. Crie uma conta em github.com e um repositorio novo (botao "New repository").
2. Na pagina do repositorio, clique em "uploading an existing file" e arraste
   TODO o conteudo desta pasta (inclusive a pasta oculta .github).
   Clique em "Commit changes".
3. Abra a aba "Actions". O "Gerar APK" roda sozinho (uns 5 a 10 minutos).
   Se nao rodar, clique em "Gerar APK" > "Run workflow".
4. Quando ficar verde, abra a execucao e, no fim da pagina, em "Artifacts",
   baixe "Corinthians-apk". Dentro do zip esta o app-debug.apk.
5. Abra o APK no celular e permita instalar de fontes desconhecidas.

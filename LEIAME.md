# Órbita 4D — Projeto APK Live Wallpaper (Cubot King Kong X 5G)

Este projeto Android Studio em Kotlin gera um **APK real de Papel de Parede Animado 4D**
com giroscópio (`TYPE_ROTATION_VECTOR`), paralaxe de profundidade, estrelas em movimento,
meteoros e faíscas da nave destruída — calibrado para a tela **1080 × 2408 (120 Hz)** do
**Cubot King Kong X 5G**.

Cena incluída: **Visor Dourado**

## Opção 1: Gerar o APK sem instalar nada (GitHub Actions — Recomendado)
1. Crie um repositório novo no GitHub (pode ser privado).
2. Envie todos os arquivos desta pasta para o repositório.
3. Abra a aba **Actions** no GitHub — o arquivo `.github/workflows/build-apk.yml`
   compila automaticamente o **app-debug.apk**!
4. Baixe o artefato `Orbita4D-APK`, descompacte no seu Cubot King Kong X 5G e instale.
5. Abra o app **Órbita 4D** e toque em **Aplicar papel de parede 4D**.

## Opção 2: Compilar no Android Studio (PC)
1. Abra esta pasta no **Android Studio Hedgehog / Ladybug** ou mais recente.
2. Aguarde o *Gradle Sync* finalizar.
3. Vá em **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
4. Copie `app/build/outputs/apk/debug/app-debug.apk` para o celular e instale.

## Dica para Cubot King Kong X 5G
- Nas configurações de bateria do Android, permita que **Órbita 4D** rode sem restrição
  para manter os **120 Hz** suaves na tela inicial e de bloqueio.

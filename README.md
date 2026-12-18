# Solrac ZIP

Administrador de archivos comprimidos para Android y navegador.

## Estructura
- `app/`: aplicación Android nativa en Kotlin.
- `web/`: aplicación web React + Vite, preparada para Vercel.

## Fase 1
- Android: crear y extraer ZIP localmente mediante Zip4j.
- Web: crear y extraer ZIP en el navegador mediante zip.js.
- La web procesa los archivos localmente; no los envía a un servidor.

## Android
Abrir el repositorio como proyecto Gradle en Android Studio o CodeAssist. Requiere JDK 17 y Android SDK 35.

## Web
Desde `web/`: `npm install`, `npm run dev` y `npm run build`.
En Vercel, configurar Root Directory = `web`, Framework = Vite y Output Directory = `dist`.

Esta es la base de la Fase 1; las siguientes fases incorporarán selector de destino, carpetas, formatos adicionales, pruebas y mejoras de accesibilidad.

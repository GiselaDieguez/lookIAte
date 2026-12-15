# Publicar LookIAte en Render y usarla en el celular

```
Celular (Safari / Chrome) ──► lookiate-app (sitio estático)
        └──HTTPS + JWT──► lookiate-api ──X-Internal-Token──► lookiate-ia ──► Gemini, remove.bg
                               └──────── PostgreSQL ────────────┘
```

`render.yaml` crea los tres servicios juntos.

## 1. Antes de empezar

- **Base de datos:** en Render, abrir la base y mirar el plan y la fecha de vencimiento. Las gratuitas vencen a los
  30 días de creadas y se borran 14 días después. Si se crea una nueva, cargar también `DB_URL`
  (`jdbc:postgresql://HOST:5432/BASE?sslmode=require`) y `DB_USERNAME` en la API y en la IA.
- **Contraseña de la base:** cambiarla (credenciales de la base en Render) y usar la nueva en el paso 3.
- **GitHub:** los tres proyectos tienen que estar subidos: `lookIAte`, `lookIAte-IA` y `lookIAte-app`.
  Pueden ser privados si se le da acceso a Render.

## 2. Crear los servicios

En Render: **New > Blueprint**, elegir el repositorio `lookIAte` y la rama que tiene `render.yaml`.

## 3. Cargar los valores que pide Render

Son secretos: se escriben solo en Render, nunca en el código.

| Variable | Servicio | Valor |
|---|---|---|
| `GEMINI_API_KEY` | lookiate-ia | clave de Google AI Studio |
| `REMOVEBG_API_KEY` | lookiate-ia | clave de remove.bg |
| `DB_PASSWORD` | lookiate-api | contraseña de la base (la IA la toma de acá) |
| `ADMIN_EMAIL`, `ADMIN_PASSWORD` | lookiate-api | cuenta de administrador |
| `AI_BASE_URL` | lookiate-api | `https://lookiate-ia.onrender.com` |
| `CORS_ALLOWED_ORIGINS` | lookiate-api | `https://lookiate-app.onrender.com` (sin `/` al final) |
| `API_BASE_URL` | lookiate-app | `https://lookiate-api.onrender.com` |

`JWT_SECRET` y `AI_INTERNAL_TOKEN` los genera Render.

**Importante:** si un nombre ya está usado, Render le agrega letras a la dirección. Cuando terminen de crearse,
comparar las direcciones reales con las de la tabla y corregir las que no coincidan. Después de cambiar
`API_BASE_URL` hay que volver a desplegar `lookiate-app`, porque la dirección queda fija al compilar.

## 4. Probar

1. `https://lookiate-ia.onrender.com/health` y `https://lookiate-api.onrender.com/health` responden `{"status":"ok"}`.
2. Abrir `https://lookiate-app.onrender.com`, crear una cuenta, cargar una prenda y generar un outfit.

## 5. Instalarla en el celular

- **iPhone:** abrir la dirección en Safari > Compartir > **Agregar a inicio**.
- **Android:** abrirla en Chrome > menú > **Agregar a pantalla principal**.

## Límites del plan gratuito

- Los servicios se duermen a los 15 minutos sin uso. La app muestra "Estamos despertando el servidor" y espera
  hasta 5 minutos. La IA arranca después que la API: si la primera prenda falla, probar de nuevo en un par de minutos.
- Antes de una presentación, abrir la app 10 minutos antes.
- 750 horas gratis por mes entre los dos servicios; dormidos no consumen.
- 512 MB de memoria por servicio: si Render avisa "out of memory", pasar ese servicio a un plan con más memoria.
- No se pueden enviar emails por SMTP: la contraseña la blanquea un administrador.
- El disco no es permanente: descargar los backups desde Administración.

## Cuando cambie lookIAte-IA

`lookIAte` usa una copia de su biblioteca en `libs/`. Actualizarla y commitearla:

```powershell
.\scripts\actualizar-ia.ps1
```

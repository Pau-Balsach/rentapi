# 🏠 RentAPI

![Java](https://img.shields.io/badge/Java_17-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot_3-6DB33F?style=for-the-badge&logo=springboot&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-4169E1?style=for-the-badge&logo=postgresql&logoColor=white)
![Supabase](https://img.shields.io/badge/Supabase-3ECF8E?style=for-the-badge&logo=supabase&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-2496ED?style=for-the-badge&logo=docker&logoColor=white)
![Render](https://img.shields.io/badge/Render-46E3B7?style=for-the-badge&logo=render&logoColor=white)

**API REST pública y open source de estadísticas del mercado de alquiler en España.**

RentAPI agrega datos de portales inmobiliarios (Idealista, Habitaclia), principalmente de Cataluña, y los transforma en estadísticas limpias y estructuradas: precios medios, tendencias mensuales, rankings por ciudad y barrio, y evaluación de pisos concretos.

> 🌐 **API Live:** https://rentapi-tuaq.onrender.com
> 📖 **Swagger UI:** https://rentapi-tuaq.onrender.com/swagger-ui/index.html

---

## ¿Qué problema resuelve?

Los portales inmobiliarios muestran pisos individuales pero no ofrecen:
- API pública gratuita con estadísticas de mercado
- Historial de precios accesible por zona
- Agregación por barrio con percentiles y tendencias

RentAPI cubre ese hueco. Su foco es la **inteligencia de mercado**; además ofrece listados de anuncios activos y, para la web y la app, búsqueda por presupuesto, historial de cada anuncio y alertas.

**Qué anuncios cuentan:** las estadísticas, la etiqueta de precio, las coincidencias y la búsqueda usan los vistos en los últimos 7 días y de 300 € o más (vista `pisos_validos`). El precio por m² solo considera anuncios de 15 a 600 m². Los listados, las coincidencias y la búsqueda ocultan además los anuncios que llevan más de 24 horas pendientes de comprobar si siguen publicados.

**Etiqueta de precio:** compara el precio por m² de un anuncio con la mediana de su barrio (vista `pisos_desviacion`). Hace falta un mínimo de 8 anuncios; hasta ±5 % se considera "en la media".

---

## Casos de uso

- Un periodista compara el precio medio del alquiler en Barcelona vs Madrid en los últimos 6 meses
- Un desarrollador construye un comparador de ciudades para decidir dónde vivir
- Un ciudadano evalúa si el piso que le ofrecen está por encima o por debajo del mercado de su barrio

---

## El proyecto RentAPI

```
Portales ──► rentapi-scrapper ──► PostgreSQL (Supabase) ◄──► rentapi (API en Render)
                    │                                            │        │
                    └──── "procesa las alertas" ────────────────►│        ├──► rentapi-web
                                                                 │        └──► rentapi-app
                                                                 └── Expo Push ──► móvil
```

| Repositorio | Función |
|---|---|
| [rentapi-scrapper](https://github.com/Pau-Balsach/rentapi-scrapper) 🔒 (privado) | Recoge los anuncios y los guarda en la base de datos |
| **rentapi** (este) | API REST: estadísticas, anuncios, alertas y notificaciones |
| [rentapi-web](https://github.com/Pau-Balsach/rentapi-web) | Web con mapa, comparador y ranking |
| [rentapi-app](https://github.com/Pau-Balsach/rentapi-app) | App Android de alertas de precio |

**Qué hace este repositorio:** es la única pieza que sirve datos a los clientes. Lee lo que escribe el scraper, atiende a la web y a la app, cruza los anuncios nuevos o rebajados con las alertas y envía las notificaciones.

---

## Stack tecnológico

| Capa | Tecnología |
|------|-----------|
| Backend | Java 17 + Spring Boot 3 |
| Base de datos | PostgreSQL via Supabase |
| ORM | Spring Data JPA + Hibernate |
| Notificaciones | Expo Push API (FCM en Android) |
| Autenticación | API Key propia (header `X-API-Key`) |
| Control de uso | Registro por API Key (tabla `api_usage_log`); límite de peticiones solo en la app |
| Documentación | Swagger UI via springdoc-openapi |
| Testing | JUnit 5 + Mockito + JaCoCo |
| CI/CD | GitHub Actions |
| Deploy | Render.com (Docker) |

---

## Primeros pasos

### 1. Obtener una API Key

```bash
curl -X POST https://rentapi-tuaq.onrender.com/api/v1/auth/register \
  -H "Content-Type: application/json" \
  -d '{"email": "tu@email.com", "nombre": "Tu Nombre"}'
```

Respuesta:
```json
{
  "apiKey": "a1b2c3d4e5f6...",
  "plan": "free",
  "requestsPerDay": 100
}
```

### 2. Usar la API

Incluye tu API Key en el header `X-API-Key` en todas las peticiones autenticadas:

```bash
curl https://rentapi-tuaq.onrender.com/api/v1/stats/ciudad/barcelona \
  -H "X-API-Key: tu_api_key"
```

---

## Endpoints

### Auth

| Método | Endpoint | Auth | Descripción |
|--------|----------|------|-------------|
| `POST` | `/api/v1/auth/register` | No | Registra un usuario y genera API Key |
| `GET` | `/api/v1/auth/me` | Sí | Info del usuario y uso actual |

### Geografía

| Método | Endpoint | Auth | Descripción |
|--------|----------|------|-------------|
| `GET` | `/api/v1/geo/comunidades` | No | Lista todas las comunidades autónomas |
| `GET` | `/api/v1/geo/provincias` | No | Lista provincias (filtrable por comunidad) |
| `GET` | `/api/v1/geo/ciudades` | No | Lista ciudades disponibles (filtrable por provincia) |
| `GET` | `/api/v1/geo/barrios` | No | Lista barrios de una ciudad |

### Estadísticas

| Método | Endpoint | Auth | Descripción |
|--------|----------|------|-------------|
| `GET` | `/api/v1/stats/ciudad/{slug}` | Sí | Estadísticas agregadas de una ciudad |
| `GET` | `/api/v1/stats/barrio/{ciudad}/{barrio}` | Sí | Estadísticas de un barrio concreto |
| `GET` | `/api/v1/stats/comparar` | Sí | Compara hasta 5 ciudades o barrios |
| `GET` | `/api/v1/stats/tendencia/{slug}` | Sí | Evolución histórica mensual de precios |
| `GET` | `/api/v1/stats/ranking` | Sí | Ranking de zonas por precio |
| `GET` | `/api/v1/stats/evaluar` | Sí | Evalúa si un precio está en mercado |

### Pisos

| Método | Endpoint | Auth | Descripción |
|--------|----------|------|-------------|
| `GET` | `/api/v1/pisos/ciudad/{slug}` | Sí | Pisos activos de una ciudad, ordenados por precio |
| `GET` | `/api/v1/pisos/barrio/{ciudad}/{barrio}` | Sí | Pisos activos de un barrio |
| `GET` | `/api/v1/pisos/precio` | Sí | Pisos por rango de precio (`ciudad`, `barrio`, `precio_min`, `precio_max`) |

### Web

Resúmenes para pintar el frontend con una sola petición. Cada fila lleva su último mes disponible (campo `mes`).

| Método | Endpoint | Auth | Descripción |
|--------|----------|------|-------------|
| `GET` | `/api/v1/web/ciudades` | Sí | `{ mes, ciudades: [{ slug, nombre, mes, precioMedio, precioMedioM2, totalMuestras }] }` |
| `GET` | `/api/v1/web/barrios` | Sí | `{ mes, barrios: [{ ciudadSlug, slug, nombre, mes, precioMedio, precioMedioM2, totalMuestras }] }`. Admite `?ciudad={slug}` |
| `GET` | `/api/v1/web/presupuesto` | Sí | Barrios con anuncios que encajan (`ciudad`, `precioMax`, opcionales `metrosMin`, `habitacionesMin`) |
| `GET` | `/api/v1/web/presupuesto/anuncios` | Sí | Anuncios de un barrio (los mismos filtros y `barrio`), máx. 100 |
| `GET` | `/api/v1/web/pisos/{id}/historial` | Sí | Desde cuándo se ve el anuncio y sus cambios de precio |

### App de alertas

La app no usa API Key: se registra una vez con un código de invitación y recibe un token propio (cabecera `X-Device-Token`).

| Método | Endpoint | Descripción |
|--------|----------|-------------|
| `POST` | `/api/v1/app/dispositivos` | Registra un dispositivo con el código de invitación |
| `PUT` | `/api/v1/app/dispositivos/push` | Guarda el token de notificaciones |
| `GET` `POST` | `/api/v1/app/alertas` | Lista y crea alertas |
| `PUT` `DELETE` | `/api/v1/app/alertas/{id}` | Edita, pausa o borra una alerta |
| `GET` | `/api/v1/app/alertas/{id}/coincidencias` | Anuncios activos que ya la cumplen |
| `GET` | `/api/v1/app/notificaciones` | Historial de avisos |
| `GET` | `/api/v1/app/seguidos` | Pisos seguidos |
| `PUT` `DELETE` | `/api/v1/app/seguidos/{pisoId}` | Sigue o deja de seguir un piso (máx. 50) |
| `GET` | `/api/v1/app/presupuesto` · `/presupuesto/anuncios` | Búsqueda por presupuesto |
| `GET` | `/api/v1/app/pisos/{pisoId}/historial` | Historial de un anuncio |

Las alertas pueden limitarse a anuncios por debajo de la mediana del barrio (`soloBajoMediana`). Los pisos seguidos avisan cuando bajan de precio o dejan de estar publicados.

### Internos

Protegidos con la cabecera `X-Internal-Secret`; los llaman los workflows del scraper.

| Método | Endpoint | Descripción |
|--------|----------|-------------|
| `POST` | `/api/v1/internal/alertas/procesar` | Cruza los eventos nuevos con las alertas y envía los avisos |
| `POST` | `/api/v1/internal/vigilancia` | Avisa si un portal lleva horas sin datos y envía lo pendiente |

### Sistema

| Método | Endpoint | Auth | Descripción |
|--------|----------|------|-------------|
| `GET` | `/api/v1/health` | No | Estado del sistema |

---

## Ejemplos

### Estadísticas de una ciudad

```bash
curl "https://rentapi-tuaq.onrender.com/api/v1/stats/ciudad/barcelona?habitaciones=2" \
  -H "X-API-Key: tu_api_key"
```

```json
{
  "ciudad": "Barcelona",
  "periodo": { "desde": "2025-11-01", "hasta": "2026-05-01" },
  "totalPisosAnalizados": 4821,
  "precioMes": {
    "media": 1423.50,
    "mediana": 1280.00,
    "min": 650.00,
    "max": 6500.00,
    "percentil25": 950.00,
    "percentil75": 1800.00
  },
  "precioM2": {
    "media": 17.30,
    "mediana": 16.10
  }
}
```

### Comparar ciudades

```bash
curl "https://rentapi-tuaq.onrender.com/api/v1/stats/comparar?zonas=barcelona,madrid,valencia&tipo=ciudad" \
  -H "X-API-Key: tu_api_key"
```

```json
{
  "comparativa": [
    { "zona": "Barcelona", "precioMedioM2": 17.30, "precioMedioMes": 1423 },
    { "zona": "Madrid",    "precioMedioM2": 15.80, "precioMedioMes": 1310 },
    { "zona": "Valencia",  "precioMedioM2": 10.20, "precioMedioMes": 890  }
  ],
  "zonaMasCara": "Barcelona",
  "zonaMasBarata": "Valencia"
}
```

### Evaluar un piso

```bash
curl "https://rentapi-tuaq.onrender.com/api/v1/stats/evaluar?ciudad=barcelona&barrio=gracia&precio=1800&habitaciones=2" \
  -H "X-API-Key: tu_api_key"
```

```json
{
  "precioConsultado": 1800,
  "precioMedioZona": 1530,
  "valoracion": "por_encima",
  "diferenciaPorcentaje": "+17.6%",
  "percentilZona": 76,
  "recomendacion": "Este precio está un 17% por encima de la media del barrio para pisos de 2 habitaciones en Gràcia."
}
```

---

## Límites de uso

Cada plan tiene una cuota diaria orientativa (Free 100, Pro 1000). Las peticiones se registran, pero **la cuota todavía no se aplica** a las API Keys. Los endpoints de la app sí tienen un límite propio y devuelven `429` al superarlo.

------|---------------|
| Free | 100 |
| Pro | 1000 |

Cuando se supera el límite, la API devuelve `429 Too Many Requests`.

---

## Ejecutar en local

### Requisitos
- JDK 17 (solo para compilar o ejecutar los tests sin Docker)
- Docker y Docker Compose
- Cuenta en Supabase (o PostgreSQL local)

### Pasos

```bash
# 1. Clona el repositorio
git clone https://github.com/Pau-Balsach/rentapi.git
cd rentapi

# 2. Define las credenciales de la base de datos (ver docker-compose.yml y la tabla de variables)

# 3. Levanta con Docker Compose
docker-compose up --build

# 4. La API estará disponible en http://localhost:8080
# Swagger UI en http://localhost:8080/swagger-ui/index.html
```

### Variables de entorno necesarias

| Variable | Descripción |
|----------|-------------|
| `SPRING_DATASOURCE_URL` | URL JDBC de tu base de datos PostgreSQL |
| `SPRING_DATASOURCE_USERNAME` | Usuario de la base de datos |
| `SPRING_DATASOURCE_PASSWORD` | Password de la base de datos |

Para las alertas (opcionales; sin las dos primeras, esas funciones quedan desactivadas):

| Variable | Descripción | Por defecto |
|----------|-------------|-------------|
| `APP_INVITE_CODE` | Código para registrar la app | — |
| `APP_INTERNAL_SECRET` | Secreto de los endpoints internos | — |
| `APP_SILENCIO_DESDE` / `APP_SILENCIO_HASTA` | Horas sin notificaciones (Madrid) | `23` / `8` |
| `APP_MAX_PUSH_DIA` | Máximo de notificaciones al día por móvil | `10` |
| `APP_HORAS_SIN_DATOS` | Horas sin anuncios antes de avisar | `12` |

---

## Tests

```bash
# Ejecutar todos los tests
mvn test

# Ver reporte de cobertura (JaCoCo)
mvn verify
# El reporte se genera en target/site/jacoco/index.html
```

---

## Nota legal

El scraping de portales como Idealista o Habitaclia puede estar restringido en sus Términos de Servicio. Este proyecto es de carácter **educativo y de portfolio**. El scraping debe mantenerse a un ritmo bajo, sin sobrecargar los servidores. El autor asume la responsabilidad del uso.

---

## Autor

**Pau Balsach** — [Portfolio](https://paubalsach-portfolio.netlify.app)


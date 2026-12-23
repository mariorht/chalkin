/* =============================================
   App Shell - JavaScript compartido para Chalkin
   Maneja autenticación, navegación y funcionalidades comunes
   ============================================= */

// Escapa valores no confiables antes de insertarlos en HTML.
// Seguro tanto en contexto de texto como entre comillas de atributo.
function escapeHtml(value) {
    if (value === null || value === undefined) return '';
    return String(value).replace(/[&<>"']/g, function (c) {
        return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c];
    });
}

// Las pantallas capturan AppShell.token al arrancar, antes de que termine el
// refresh. Este wrapper inyecta el token vigente y reintenta una vez tras
// renovarlo, sin que cada plantilla tenga que esperar.
const nativeFetch = window.fetch.bind(window);
window.fetch = async function(input, init = {}) {
    const url = typeof input === 'string' ? input : (input && input.url) || '';
    const isApi = url.indexOf('/api/') !== -1;
    const isAuth = url.indexOf('/api/auth/login') !== -1
        || url.indexOf('/api/auth/refresh') !== -1
        || url.indexOf('/api/auth/logout') !== -1;
    if (!isApi || isAuth) return nativeFetch(input, init);

    if (!AppShell.token) await AppShell.refreshSession();
    const headers = new Headers(init.headers || {});
    if (AppShell.token) headers.set('Authorization', `Bearer ${AppShell.token}`);
    let response = await nativeFetch(input, { ...init, headers });
    if (response.status === 401 && await AppShell.refreshSession()) {
        headers.set('Authorization', `Bearer ${AppShell.token}`);
        response = await nativeFetch(input, { ...init, headers });
    }
    return response;
};

const AppShell = {
    API_URL: '/api',
    
    // Estado del usuario. El access token vive solo en memoria; la sesión
    // larga se guarda en una cookie HttpOnly que el JavaScript no puede leer.
    user: null,
    token: null,
    refreshPromise: null,
    
    // Inicializar el app shell
    init: async function(options = {}) {
        this.loadUser();
        document.body.classList.add('has-app-shell');
        await this.refreshSession();

        if (options.requireAuth !== false && !this.token) {
            window.location.href = '/login';
            return false;
        }

        // Renderizar el shell
        this.renderHeader();
        this.renderBottomNav(options.activePage || '');
        this.renderAndroidAppBanner(options.activePage || '');

        // Refrescar los datos del usuario desde el servidor y repintar el header
        // (así se recoge, por ejemplo, una foto de perfil subida después del login)
        if (this.token) {
            this.refreshUser();
            this.loadFriendRequestsCount();
            if (options.activePage !== 'wrapped' && window.location.pathname !== '/achievements') {
                this.checkNewAchievements();
            }
        }

        // Decoración de Halloween (29-31 de octubre), cada vez que se abre
        // el dashboard.
        this.startHalloween(options.activePage || '');
        // Nieve y Papá Noel en trineo durante Navidad (20 de diciembre - 6 de enero).
        this.startChristmas(options.activePage || '');

        return true;
    },

    // Renueva el access token usando la cookie HttpOnly. Solo se hace una
    // petición a la vez aunque varias pantallas arranquen en paralelo.
    refreshSession: async function() {
        if (this.refreshPromise) return this.refreshPromise;
        this.refreshPromise = (async () => {
            try {
                const response = await fetch('/api/auth/refresh', {
                    method: 'POST',
                    credentials: 'same-origin',
                });
                if (!response.ok) {
                    this.token = null;
                    return false;
                }
                const data = await response.json();
                this.token = data.access_token || null;
                if (data.user) {
                    this.user = data.user;
                    localStorage.setItem('user', JSON.stringify(data.user));
                }
                return !!this.token;
            } catch (error) {
                this.token = null;
                return false;
            } finally {
                this.refreshPromise = null;
            }
        })();
        return this.refreshPromise;
    },


    // Animación de murciélagos para Halloween. Se lanza cada vez que se abre
    // el dashboard (29-31 de octubre), con un vuelo en tres dimensiones.
    startHalloween: function(activePage) {
        if (activePage !== 'dashboard') return;

        const now = new Date();
        const isHalloween = now.getMonth() === 9 && now.getDate() >= 29 && now.getDate() <= 31;
        if (!isHalloween) return;

        if (window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches) {
            return;
        }

        const style = document.createElement('style');
        style.textContent = `
            #halloween-bats {
                position: fixed;
                inset: 0;
                overflow: hidden;
                pointer-events: none;
                z-index: 9000;
                perspective: 900px;
            }
            #halloween-bats .bat {
                position: absolute;
                top: var(--top);
                left: var(--start);
                width: var(--size);
                height: var(--size);
                color: #1A1A2E;
                opacity: 0;
                transform-style: preserve-3d;
                animation: halloween-fly var(--duration) ease-in-out var(--delay) forwards;
                will-change: transform, opacity;
            }
            #halloween-bats .bat-flip { width: 100%; height: 100%; }
            #halloween-bats .from-right .bat-flip { transform: scaleX(-1); }
            #halloween-bats svg {
                display: block;
                width: 100%;
                height: 100%;
                animation: halloween-flap .18s ease-in-out infinite alternate;
            }
            @keyframes halloween-fly {
                0% {
                    opacity: 0;
                    transform: translate3d(0, 0, 0) rotateZ(0deg) scale(.7);
                }
                12% { opacity: .9; }
                32% {
                    transform: translate3d(var(--x1), var(--y1), 55px)
                               rotateZ(var(--r1)) scale(1.08);
                }
                56% {
                    transform: translate3d(var(--x2), var(--y2), 90px)
                               rotateZ(var(--r2)) scale(1.16);
                }
                78% {
                    opacity: .9;
                    transform: translate3d(var(--x3), var(--y1), 45px)
                               rotateZ(var(--r1)) scale(1.02);
                }
                100% {
                    opacity: 0;
                    transform: translate3d(var(--dx), var(--drift), 0)
                               rotateZ(0deg) scale(.72);
                }
            }
            @keyframes halloween-flap {
                from { transform: scaleY(1); }
                to   { transform: scaleY(.7); }
            }
        `;
        document.head.appendChild(style);

        const layer = document.createElement('div');
        layer.id = 'halloween-bats';
        layer.setAttribute('aria-hidden', 'true');

        const batSvg = '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M12 4c-.6 0-1 .4-1.2 1C9.5 3.7 7.4 3 5 3 3.5 3 2 3.3.5 3.9 2.2 5 3.4 6.3 4 7.8c-1 .2-1.9.7-2.7 1.4 2 .4 3.5 1.3 4.5 2.7-.7.7-1.2 1.6-1.5 2.6 1.8-.5 3.3-.4 4.6.3 1.2.6 2.2 1.6 3.1 3 1-1.4 1.9-2.4 3.1-3 1.3-.7 2.8-.8 4.6-.3-.3-1-.8-1.9-1.5-2.6 1-1.4 2.5-2.3 4.5-2.7-.8-.7-1.7-1.2-2.7-1.4.6-1.5 1.8-2.8 3.5-3.9C20.5 3.3 19 3 17.5 3c-2.4 0-4.5.7-5.8 2-.2-.6-.6-1-1.2-1z"/></svg>';

        const vw = window.innerWidth;
        const count = vw < 600 ? 6 : 10;

        for (let i = 0; i < count; i++) {
            const fromLeft = Math.random() > 0.5;
            const size = 16 + Math.random() * 16;
            const top = 8 + Math.random() * 78;
            const duration = 2.8 + Math.random() * 1.8;
            const delay = Math.random() * 1.2;

            // Trayectoria: cruza la pantalla con dos desvíos verticales y
            // ligera inclinación, como si planease.
            const startX = fromLeft ? -48 : vw + 48;
            const dx = fromLeft ? vw + 96 : -(vw + 96);
            const y1 = Math.random() * 14 - 7;
            const y2 = Math.random() * 20 - 10;
            const drift = Math.random() * 16 - 8;
            const r1 = Math.random() * 18 - 9;
            const r2 = Math.random() * 24 - 12;

            const bat = document.createElement('div');
            bat.className = 'bat' + (fromLeft ? ' from-left' : ' from-right');
            bat.style.setProperty('--size', `${size}px`);
            bat.style.setProperty('--top', `${top}vh`);
            bat.style.setProperty('--duration', `${duration}s`);
            bat.style.setProperty('--delay', `${delay}s`);
            bat.style.setProperty('--start', `${startX}px`);
            bat.style.setProperty('--dx', `${dx}px`);
            bat.style.setProperty('--x1', `${dx * 0.32}px`);
            bat.style.setProperty('--x2', `${dx * 0.56}px`);
            bat.style.setProperty('--x3', `${dx * 0.78}px`);
            bat.style.setProperty('--y1', `${y1}vh`);
            bat.style.setProperty('--y2', `${y2}vh`);
            bat.style.setProperty('--drift', `${drift}vh`);
            bat.style.setProperty('--r1', `${r1}deg`);
            bat.style.setProperty('--r2', `${r2}deg`);
            bat.innerHTML = `<div class="bat-flip">${batSvg}</div>`;
            layer.appendChild(bat);
        }

        document.body.appendChild(layer);
        // Limpieza por si alguna animación no termina
        setTimeout(() => layer.remove(), 8000);
    },

    // Nieve y Papá Noel en trineo para Navidad (20 de diciembre - 6 de enero).
    // La animación es decorativa, no bloquea clics y respeta reduced-motion.
    startChristmas: function(activePage) {
        if (activePage !== 'dashboard') return;

        const now = new Date();
        const month = now.getMonth();
        const day = now.getDate();
        const isChristmas = (month === 11 && day >= 20) || (month === 0 && day <= 6);
        if (!isChristmas) return;

        if (window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches) {
            return;
        }
        if (document.getElementById('christmas-overlay')) return;

        const style = document.createElement('style');
        style.id = 'christmas-style';
        style.textContent = `
            #christmas-overlay {
                position: fixed;
                inset: 0;
                overflow: hidden;
                pointer-events: none;
                z-index: 9000;
            }
            #christmas-overlay .ch-snowflake,
            #christmas-overlay .ch-snowdot {
                position: absolute;
                top: 0;
                left: var(--left);
                will-change: transform;
                animation: ch-snow-fall var(--dur) linear var(--delay) infinite;
            }
            #christmas-overlay .ch-snowflake {
                color: rgba(132, 178, 236, .72);
                text-shadow: 0 0 7px rgba(255, 255, 255, .95);
                font-family: Arial, sans-serif;
                font-size: var(--size);
                line-height: 1;
            }
            #christmas-overlay .ch-snowdot {
                width: var(--size);
                height: var(--size);
                border-radius: 50%;
                background: rgba(150, 195, 245, .8);
                box-shadow: 0 0 6px rgba(255, 255, 255, .95);
            }
            @keyframes ch-snow-fall {
                0% {
                    transform: translate3d(0, -6vh, 0) rotate(0deg);
                    opacity: 0;
                }
                8% { opacity: var(--o); }
                92% { opacity: var(--o); }
                100% {
                    transform: translate3d(var(--drift), 106vh, 0) rotate(360deg);
                    opacity: 0;
                }
            }
            #christmas-overlay .ch-sleigh-fly {
                position: absolute;
                top: 0;
                left: 0;
                width: 100%;
                height: 100%;
                opacity: 0;
                will-change: transform, opacity;
                animation: ch-sleigh-fly 14s linear -3.4s infinite;
            }
            @keyframes ch-sleigh-fly {
                0% {
                    transform: translate3d(-38%, calc(50vh + 24vw), 0);
                    opacity: 0;
                }
                7% { opacity: 1; }
                22% {
                    transform: translate3d(-2%, calc(50vh + 13.2vw), 0);
                }
                45% {
                    transform: translate3d(38%, calc(50vh + 1.2vw), 0);
                }
                68% {
                    transform: translate3d(78%, calc(50vh - 10.8vw), 0);
                }
                88% {
                    transform: translate3d(108%, calc(50vh - 19.8vw), 0);
                }
                93% { opacity: 1; }
                100% {
                    transform: translate3d(122%, calc(50vh - 24vw), 0);
                    opacity: 0;
                }
            }
            #christmas-overlay .ch-sleigh-bob {
                position: absolute;
                left: 0;
                top: 0;
                width: clamp(260px, 38vw, 540px);
                aspect-ratio: 2601 / 734;
                transform-origin: 50% 50%;
                animation: ch-sleigh-bob 2s ease-in-out infinite alternate;
                will-change: transform;
                filter: drop-shadow(0 5px 4px rgba(15, 23, 42, .34))
                        drop-shadow(0 0 12px rgba(255, 140, 70, .58));
            }
            @keyframes ch-sleigh-bob {
                from { transform: translateY(-4px) rotate(-9deg); }
                to   { transform: translateY(4px) rotate(-4deg); }
            }
            #christmas-overlay .ch-sleigh {
                position: absolute;
                inset: 0;
                background: linear-gradient(
                    132deg,
                    #FFBE7A 0%,
                    #FF8B3D 32%,
                    #FF6B35 66%,
                    #BD4510 100%
                );
                -webkit-mask: url('/static/img/santa-sleigh.svg') center / contain no-repeat;
                mask: url('/static/img/santa-sleigh.svg') center / contain no-repeat;
            }
            #christmas-overlay .ch-sparkle,
            #christmas-overlay .ch-star {
                position: absolute;
                animation: ch-twinkle var(--dur) ease-in-out var(--delay) infinite alternate;
            }
            #christmas-overlay .ch-sparkle {
                border-radius: 50%;
                background: #FFD08A;
                box-shadow: 0 0 7px rgba(255, 140, 60, .95);
            }
            #christmas-overlay .ch-star {
                color: #FFD08A;
                font-size: 12px;
                line-height: 1;
                text-shadow: 0 0 8px rgba(255, 140, 60, .95);
            }
            @keyframes ch-twinkle {
                from { opacity: .25; transform: scale(.75); }
                to { opacity: 1; transform: scale(1.15); }
            }
        `;
        document.head.appendChild(style);

        const layer = document.createElement('div');
        layer.id = 'christmas-overlay';
        layer.setAttribute('aria-hidden', 'true');

        // Nieve: copos y puntos en proporciones variables.
        const flakeCount = window.innerWidth < 600 ? 34 : 64;
        for (let i = 0; i < flakeCount; i++) {
            const el = document.createElement('span');
            const isFlake = i % 4 === 0;
            el.className = isFlake ? 'ch-snowflake' : 'ch-snowdot';
            const duration = 9 + Math.random() * 8;
            el.style.setProperty('--left', `${(Math.random() * 100).toFixed(2)}%`);
            el.style.setProperty('--dur', `${duration.toFixed(2)}s`);
            el.style.setProperty('--delay', `${(-Math.random() * duration).toFixed(2)}s`);
            el.style.setProperty('--drift', `${(Math.random() * 70 - 35).toFixed(1)}px`);
            el.style.setProperty('--o', (0.35 + Math.random() * 0.5).toFixed(2));
            if (isFlake) {
                el.textContent = '❄';
                el.style.setProperty('--size', `${(10 + Math.random() * 12).toFixed(1)}px`);
            } else {
                el.style.setProperty('--size', `${(2.5 + Math.random() * 4.5).toFixed(1)}px`);
            }
            layer.appendChild(el);
        }

        // Papá Noel con trineo y renos, cruzando la pantalla en diagonal.
        const sleigh = document.createElement('div');
        sleigh.className = 'ch-sleigh-fly';
        const sparkles = [];
        for (let i = 0; i < 12; i++) {
            const left = -30 + Math.random() * 32;
            const top = 24 + Math.random() * 62;
            const duration = 1.3 + Math.random() * 1.8;
            const delay = -Math.random() * 2.2;
            if (i % 3 === 0) {
                sparkles.push(
                    `<span class="ch-star" style="left:${left.toFixed(1)}%;top:${top.toFixed(1)}%;` +
                    `--dur:${duration.toFixed(2)}s;--delay:${delay.toFixed(2)}s">✦</span>`
                );
            } else {
                const size = 2.5 + Math.random() * 4.5;
                sparkles.push(
                    `<span class="ch-sparkle" style="left:${left.toFixed(1)}%;top:${top.toFixed(1)}%;` +
                    `width:${size.toFixed(1)}px;height:${size.toFixed(1)}px;` +
                    `--dur:${duration.toFixed(2)}s;--delay:${delay.toFixed(2)}s"></span>`
                );
            }
        }
        sleigh.innerHTML =
            `<div class="ch-sleigh-bob">` +
            `<div class="ch-sleigh"></div>${sparkles.join('')}` +
            `</div>`;
        layer.appendChild(sleigh);

        document.body.appendChild(layer);
    },

    // Registrar service worker y suscribir push
    setupPush: async function() {
        // DESACTIVADO TEMPORALMENTE - Descomentar cuando se quiera usar
        return;
        /*
        if (!('serviceWorker' in navigator) || !('PushManager' in window)) return;
        if (Notification.permission === 'denied') return;
        try {
            const registration = await navigator.serviceWorker.register('/sw.js');
            await navigator.serviceWorker.ready;

            // Obtener public key
            const keyRes = await fetch(`${this.API_URL}/notifications/public-key`);
            if (!keyRes.ok) return;
            const { public_key } = await keyRes.json();
            if (!public_key) return;

            // Revisar suscripción existente
            let subscription = await registration.pushManager.getSubscription();
            if (!subscription) {
                subscription = await registration.pushManager.subscribe({
                    userVisibleOnly: true,
                    applicationServerKey: this.urlBase64ToUint8Array(public_key)
                });
            }

            // Enviar suscripción al backend
            const payload = {
                endpoint: subscription.endpoint,
                p256dh: this.arrayBufferToBase64(subscription.getKey('p256dh')),
                auth: this.arrayBufferToBase64(subscription.getKey('auth'))
            };

            await fetch(`${this.API_URL}/notifications/subscribe`, {
                method: 'POST',
                headers: {
                    'Content-Type': 'application/json',
                    'Authorization': `Bearer ${this.token}`
                },
                body: JSON.stringify(payload)
            });
        } catch (e) {
            console.warn('Push setup failed', e);
        }
        */
    },

    urlBase64ToUint8Array: function(base64String) {
        const padding = '='.repeat((4 - base64String.length % 4) % 4);
        const base64 = (base64String + padding).replace(/-/g, '+').replace(/_/g, '/');
        const rawData = atob(base64);
        const outputArray = new Uint8Array(rawData.length);
        for (let i = 0; i < rawData.length; ++i) {
            outputArray[i] = rawData.charCodeAt(i);
        }
        return outputArray;
    },

    arrayBufferToBase64: function(buffer) {
        const bytes = new Uint8Array(buffer);
        let binary = '';
        for (let i = 0; i < bytes.byteLength; i++) {
            binary += String.fromCharCode(bytes[i]);
        }
        return btoa(binary);
    },
    
    // Cargar datos del usuario desde localStorage
    loadUser: function() {
        try {
            const userStr = localStorage.getItem('user');
            if (userStr && userStr !== 'undefined') {
                this.user = JSON.parse(userStr);
            }
        } catch (e) {
            console.error('Error parsing user:', e);
            this.user = {};
        }
    },

    // Refrescar los datos del usuario desde la API y repintar el header si cambian
    refreshUser: async function() {
        try {
            const res = await this.fetchWithAuth(`${this.API_URL}/auth/me`);
            if (res.status === 401) return;
            if (!res.ok) return;

            const fresh = await res.json();
            const user = {
                id: fresh.id,
                username: fresh.username,
                email: fresh.email,
                profile_picture: fresh.profile_picture,
            };

            // ¿Cambió algo relevante para el header?
            const prev = this.user || {};
            const changed = prev.username !== user.username
                || prev.profile_picture !== user.profile_picture;

            this.user = user;
            localStorage.setItem('user', JSON.stringify(user));

            if (changed) {
                this.renderHeader();
            }
        } catch (e) {
            // Silencioso: si falla, se mantiene lo que hubiera en localStorage
            console.error('Error refreshing user:', e);
        }
    },
    
    // Obtener inicial del usuario
    getUserInitial: function() {
        if (this.user && this.user.username) {
            return this.user.username.charAt(0).toUpperCase();
        }
        return '?';
    },
    
    // Obtener foto de perfil
    getProfilePicture: function() {
        return (this.user && this.user.profile_picture) || null;
    },
    
    // Obtener nombre de usuario
    getUsername: function() {
        return (this.user && this.user.username) || 'Usuario';
    },
    
    // Renderizar el header
    renderHeader: function() {
        const existingHeader = document.querySelector('.app-header');
        if (existingHeader) {
            existingHeader.remove();
        }
        
        const header = document.createElement('header');
        header.className = 'app-header';
        
        const profilePic = this.getProfilePicture();
        const avatarContent = profilePic 
            ? `<img src="${escapeHtml(profilePic)}" alt="Perfil">` 
            : escapeHtml(this.getUserInitial());
        
        const username = escapeHtml(this.getUsername());
        
        header.innerHTML = `
            <a href="/dashboard" class="logo">
                <span class="logo-icon"><img src="/static/icons/logoChalkin_v2_48.png" alt="Chalkin"></span>
                <span>Chalkin</span>
            </a>
            <div class="user-section">
                <span class="user-name">${username}</span>
                <a href="/profile" class="user-avatar" title="${username}">${avatarContent}</a>
                <button class="btn-logout" onclick="AppShell.logout()">Salir</button>
            </div>
        `;
        
        document.body.insertBefore(header, document.body.firstChild);
    },
    
    // Banner para ofrecer la app nativa a quienes entran desde Android.
    renderAndroidAppBanner: function(activePage) {
        if (activePage === 'wrapped') return;
        if (document.getElementById('androidAppBanner')) return;
        if (!/Android/i.test(navigator.userAgent)) return;
        try {
            const until = Number(localStorage.getItem('chalkin_android_banner_until') || 0);
            if (Date.now() < until) return;
        } catch (error) {
            /* sin storage: se muestra igualmente */
        }
        const header = document.querySelector('.app-header');
        if (!header) return;

        const banner = document.createElement('div');
        banner.id = 'androidAppBanner';
        banner.className = 'android-app-banner';
        banner.innerHTML = `
            <span class="android-app-banner-icon" aria-hidden="true">
                <svg viewBox="0 0 24 24" fill="currentColor"><path d="M17 1.01L7 1c-1.1 0-2 .9-2 2v18c0 1.1.9 2 2 2h10c1.1 0 2-.9 2-2V3c0-1.1-.9-1.99-2-1.99zM17 19H7V5h10v14zm-5 2c-.55 0-1-.45-1-1s.45-1 1-1 1 .45 1 1-.45 1-1 1z"/></svg>
            </span>
            <span class="android-app-banner-copy">
                <strong>Chalkin para Android</strong>
                <span>Descarga la app nativa: offline, Chalkin Sense y avisos de actualización.</span>
            </span>
            <a class="android-app-banner-cta"
               href="https://github.com/mariorht/chalkin/releases/latest/download/chalkin.apk"
               rel="noopener">Descargar</a>
            <button type="button" class="android-app-banner-close" aria-label="Cerrar aviso">×</button>
        `;
        header.insertAdjacentElement('afterend', banner);
        banner.querySelector('.android-app-banner-close').addEventListener('click', () => {
            try {
                localStorage.setItem(
                    'chalkin_android_banner_until',
                    String(Date.now() + 30 * 24 * 60 * 60 * 1000),
                );
            } catch (error) {
                /* sin storage */
            }
            banner.remove();
        });
    },

    // Renderizar la navegación inferior
    renderBottomNav: function(activePage) {
        const existingNav = document.querySelector('.bottom-nav');
        if (existingNav) {
            existingNav.remove();
        }
        
        const nav = document.createElement('nav');
        nav.className = 'bottom-nav';
        nav.id = 'bottomNav';
        
        const navItems = [
            { id: 'dashboard', href: '/dashboard', icon: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M10 20v-6h4v6h5v-8h3L12 3 2 12h3v8z"/></svg>', label: 'Inicio' },
            { id: 'profile', href: `/users?id=${this.user?.id || ''}`, icon: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M12 12c2.21 0 4-1.79 4-4s-1.79-4-4-4-4 1.79-4 4 1.79 4 4 4zm0 2c-2.67 0-8 1.34-8 4v2h16v-2c0-2.66-5.33-4-8-4z"/></svg>', label: 'Yo' },
            { id: 'feed', href: '/feed', icon: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M16 3H5c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h14c1.1 0 2-.9 2-2V8l-5-5zM7 7h5v2H7V7zm10 10H7v-2h10v2zm0-4H7v-2h10v2z"/></svg>', label: 'Feed' },
            { id: 'stats', href: '/stats', icon: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M19 3H5c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h14c1.1 0 2-.9 2-2V5c0-1.1-.9-2-2-2zM9 17H7v-7h2v7zm4 0h-2V7h2v10zm4 0h-2v-4h2v4z"/></svg>', label: 'Stats' },
            { id: 'gyms', href: '/gyms', icon: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M12 7V3H2v18h20V7H12zM6 19H4v-2h2v2zm0-4H4v-2h2v2zm0-4H4V9h2v2zm0-4H4V5h2v2zm4 12H8v-2h2v2zm0-4H8v-2h2v2zm0-4H8V9h2v2zm0-4H8V5h2v2zm10 12h-8v-2h2v-2h-2v-2h2v-2h-2V9h8v10zm-2-8h-2v2h2v-2zm0 4h-2v2h2v-2z"/></svg>', label: 'Gyms' }
        ];
        
        nav.innerHTML = navItems.map(item => `
            <a href="${item.href}" class="${activePage === item.id ? 'active' : ''}" data-nav="${item.id}">
                <span class="nav-icon">${item.icon}</span>
                ${item.hasBadge ? '<span class="nav-badge" id="friendsBadge" style="display: none;">0</span>' : ''}
            </a>
        `).join('');
        
        document.body.appendChild(nav);
    },
    
    // Cargar contador de solicitudes de amistad
    loadFriendRequestsCount: async function() {
        try {
            const response = await this.fetchWithAuth(`${this.API_URL}/social/friends/requests`);
            if (!response || !response.ok) return;
            
            const requests = await response.json();
            const badge = document.getElementById('friendsBadge');
            
            if (badge && requests.length > 0) {
                badge.textContent = requests.length > 9 ? '9+' : requests.length;
                badge.style.display = 'flex';
            }
        } catch (error) {
            console.error('Error loading friend requests count:', error);
        }
    },
    
    // Actualizar badge de amigos
    updateFriendsBadge: function(count) {
        const badge = document.getElementById('friendsBadge');
        if (badge) {
            if (count > 0) {
                badge.textContent = count > 9 ? '9+' : count;
                badge.style.display = 'flex';
            } else {
                badge.style.display = 'none';
            }
        }
    },
    
    // Fetch con autenticación (reintenta una vez tras renovar el token)
    fetchWithAuth: async function(url, options = {}) {
        if (!this.token) await this.refreshSession();
        const headers = {
            ...options.headers,
            'Authorization': `Bearer ${this.token}`,
        };
        let response = await fetch(url, { ...options, headers });
        if (response.status === 401) {
            const refreshed = await this.refreshSession();
            if (!refreshed) {
                this.logout();
                return null;
            }
            response = await fetch(url, {
                ...options,
                headers: {
                    ...options.headers,
                    'Authorization': `Bearer ${this.token}`,
                },
            });
        }
        return response;
    },
    
    // Cerrar sesión (revoca la cookie y limpia el estado en memoria)
    logout: function() {
        fetch('/api/auth/logout', {
            method: 'POST',
            credentials: 'same-origin',
        }).catch(() => {});
        this.token = null;
        this.user = null;
        localStorage.removeItem('user');
        window.location.href = '/login';
    },
    
    // Establecer página activa
    setActivePage: function(pageId) {
        const navLinks = document.querySelectorAll('.bottom-nav a');
        navLinks.forEach(link => {
            link.classList.remove('active');
            if (link.dataset.nav === pageId) {
                link.classList.add('active');
            }
        });
    },

    // Cargar medals.js bajo demanda solo cuando haya logros sin ver
    _ensureMedalsScript: function() {
        if (window.Medals) return Promise.resolve();
        if (this._medalsPromise) return this._medalsPromise;
        this._medalsPromise = new Promise((resolve, reject) => {
            const s = document.createElement('script');
            s.src = '/static/js/medals.js';
            s.onload = () => resolve();
            s.onerror = reject;
            document.head.appendChild(s);
        });
        return this._medalsPromise;
    },

    // Comprobar logros recién desbloqueados y mostrar modal celebratorio
    checkNewAchievements: async function() {
        if (!this.token || this._checkingAchievements) return;
        this._checkingAchievements = true;
        try {
            const res = await this.fetchWithAuth(`${this.API_URL}/achievements/unseen`);
            if (!res || !res.ok) return;
            const data = await res.json();
            const unlocks = (data && data.unlocks) || [];
            if (unlocks.length === 0) return;
            await this._ensureMedalsScript();
            this._showAchievementUnlockModal(unlocks);
        } catch (e) {
            console.warn('Error checking unseen achievements:', e);
        } finally {
            this._checkingAchievements = false;
        }
    },

    _markAchievementsSeen: function(ids) {
        return this.fetchWithAuth(`${this.API_URL}/achievements/mark-seen`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ ids: ids || null }),
        }).catch(() => {});
    },

    _showAchievementUnlockModal: function(unlocks) {
        const existing = document.getElementById('chalkinAchUnlockBackdrop');
        if (existing) existing.remove();

        if (!document.getElementById('chalkinAchUnlockStyles')) {
            const style = document.createElement('style');
            style.id = 'chalkinAchUnlockStyles';
            style.textContent = `
                #chalkinAchUnlockBackdrop {
                    position: fixed; inset: 0; z-index: 9500;
                    background: rgba(11, 11, 18, 0.62);
                    display: flex; align-items: center; justify-content: center;
                    padding: 1rem;
                }
                .ch-unlock-card {
                    width: 100%; max-width: 400px; max-height: 86vh;
                    background: #FFFFFF; border-radius: 14px;
                    padding: 1.5rem 1.35rem 1.25rem;
                    display: flex; flex-direction: column; align-items: center;
                    text-align: center; overflow: hidden;
                    font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif;
                }
                .ch-unlock-kicker {
                    font-size: 0.7rem; font-weight: 800; letter-spacing: 0.1em;
                    text-transform: uppercase; color: #FF6B35; margin-bottom: 0.5rem;
                }
                .ch-unlock-title {
                    font-size: 1.25rem; font-weight: 800; color: #16181D;
                    letter-spacing: -0.02em; margin-top: 0.5rem;
                }
                .ch-unlock-tier {
                    font-size: 0.75rem; font-weight: 700; color: #6B7280;
                    margin-top: 0.15rem;
                }
                .ch-unlock-desc {
                    font-size: 0.85rem; color: #6B7280; line-height: 1.4;
                    margin-top: 0.4rem; max-width: 300px;
                }
                .ch-unlock-grid {
                    display: grid; grid-template-columns: repeat(3, 1fr);
                    gap: 0.85rem 0.5rem; width: 100%;
                    overflow-y: auto; max-height: 46vh;
                    margin-top: 1rem; padding: 0.5rem 0.15rem;
                    border-top: 1px solid #ECECEC; border-bottom: 1px solid #ECECEC;
                }
                .ch-unlock-mini {
                    display: flex; flex-direction: column; align-items: center;
                    gap: 0.25rem; min-width: 0;
                }
                .ch-unlock-mini-title {
                    font-size: 0.7rem; font-weight: 700; color: #16181D; line-height: 1.2;
                }
                .ch-unlock-actions {
                    display: flex; gap: 0.6rem; width: 100%; margin-top: 1.15rem;
                }
                .ch-unlock-btn {
                    flex: 1; padding: 0.7rem 0.9rem; border-radius: 8px;
                    font-size: 0.85rem; font-weight: 700; cursor: pointer; border: none;
                    text-decoration: none; text-align: center;
                }
                .ch-unlock-btn-primary { background: #FF6B35; color: #FFFFFF; }
                .ch-unlock-btn-ghost { background: transparent; color: #16181D; border: 1px solid #ECECEC; }
            `;
            document.head.appendChild(style);
        }

        const allIds = unlocks.map(u => u.id);
        const backdrop = document.createElement('div');
        backdrop.id = 'chalkinAchUnlockBackdrop';
        backdrop.setAttribute('role', 'dialog');
        backdrop.setAttribute('aria-modal', 'true');

        let idx = 0;
        const isBatch = unlocks.length > 3;

        const closeAndMark = (goToAchievements) => {
            this._markAchievementsSeen(allIds);
            backdrop.remove();
            if (goToAchievements) {
                window.location.href = '/achievements';
            }
        };

        const renderContent = () => {
            if (isBatch) {
                backdrop.innerHTML = `
                    <div class="ch-unlock-card">
                        <div class="ch-unlock-kicker">Nuevos logros desbloqueados</div>
                        <div class="ch-unlock-title" style="margin-top:0;">¡${unlocks.length} logros conseguidos!</div>
                        <div class="ch-unlock-desc">Ya puedes consultar tus medallas y sus fechas en tu perfil.</div>
                        <div class="ch-unlock-grid">
                            ${unlocks.map(u => `
                                <div class="ch-unlock-mini">
                                    ${window.Medals.renderSvg(u, 64)}
                                    <span class="ch-unlock-mini-title">${escapeHtml(u.title)}</span>
                                </div>
                            `).join('')}
                        </div>
                        <div class="ch-unlock-actions">
                            <button type="button" class="ch-unlock-btn ch-unlock-btn-ghost" data-ch-close="1">Cerrar</button>
                            <button type="button" class="ch-unlock-btn ch-unlock-btn-primary" data-ch-open="1">Ver mis logros</button>
                        </div>
                    </div>
                `;
            } else {
                const u = unlocks[idx];
                const hasMore = idx < unlocks.length - 1;
                const kicker = unlocks.length > 1
                    ? `Nuevo logro (${idx + 1}/${unlocks.length}) · ${escapeHtml(u.category_name)}`
                    : `Nuevo logro · ${escapeHtml(u.category_name)}`;
                backdrop.innerHTML = `
                    <div class="ch-unlock-card">
                        <div class="ch-unlock-kicker">${kicker}</div>
                        ${window.Medals.renderSvg(u, 136)}
                        <div class="ch-unlock-title">${escapeHtml(u.title)}</div>
                        <div class="ch-unlock-tier">${escapeHtml(window.Medals.tierLabel(u.display_tier))} · ${escapeHtml(window.Medals.formatDate(u.unlocked_at))}</div>
                        <div class="ch-unlock-desc">${escapeHtml(u.description)}</div>
                        <div class="ch-unlock-actions">
                            <button type="button" class="ch-unlock-btn ch-unlock-btn-ghost" data-ch-open="1">Ver logros</button>
                            ${hasMore
                                ? '<button type="button" class="ch-unlock-btn ch-unlock-btn-primary" data-ch-next="1">Siguiente</button>'
                                : '<button type="button" class="ch-unlock-btn ch-unlock-btn-primary" data-ch-close="1">¡Genial!</button>'
                            }
                        </div>
                    </div>
                `;
            }

            const btnClose = backdrop.querySelector('[data-ch-close]');
            const btnOpen = backdrop.querySelector('[data-ch-open]');
            const btnNext = backdrop.querySelector('[data-ch-next]');
            if (btnClose) btnClose.addEventListener('click', () => closeAndMark(false));
            if (btnOpen) btnOpen.addEventListener('click', () => closeAndMark(true));
            if (btnNext) btnNext.addEventListener('click', () => { idx += 1; renderContent(); });
        };

        backdrop.addEventListener('click', (e) => {
            if (e.target === backdrop) closeAndMark(false);
        });

        renderContent();
        document.body.appendChild(backdrop);
    }
};

// Exponer globalmente
window.AppShell = AppShell;

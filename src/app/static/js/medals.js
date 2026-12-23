/* =============================================
   Medals - Renderizador SVG paramétrico de medallas Chalkin
   Silueta Volumen Chapa (120x146), sin trama interior, rombos bajo la punta.
   Uso: Medals.renderSvg(achievement, 88)
   ============================================= */
(function () {
    const ICON_PATHS = {
        carabiner: '<path d="M15.8 15.6c-.5 1.8-1.8 4.4-4.7 5.6-2.7 1.1-5.8.1-6.9-2.2-.9-1.9-1.1-4.8-1.1-7.4 0-2.8.3-5.6 1.5-7.4C5.9 2.2 8.7 1.8 11.4 2.5c3.1.8 6.4 3.4 6.4 6.9 0 1.4-.5 2.4-1.6 2.5-1 .1-1.7-.4-1.7-1.4 0-1.9-1.9-3.9-4.1-4.6-1.5-.5-3-.2-3.5 1.1-.6 1.4-.7 3.6-.7 5.5 0 2 .2 4.1.9 5.3.7 1.2 2.7 1.2 4-.1.7-.7 1.3-2 1.6-3l3.1.9z"/><path d="M12.5 13.5l4.4 1-.6 2.2-4.2-.9z"/>',
        holds: '<polygon points="7.5,4 13,6.2 12,11.5 6,12 3.5,8"/><polygon points="15.5,7 20.5,9.5 19.5,14.5 14.5,14"/><polygon points="8,14 14.5,14.5 15.5,20 7,20.5 4.5,17"/>',
        session: '<path d="M5 4h14a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2zm0 4v10h14V8H5zm5.2 7.8L7.4 13l1.4-1.4 1.4 1.4 4.2-4.2 1.4 1.4-5.6 5.6z"/>',
        stack: '<path d="M12 3L3 8l9 5 9-5-9-5zm-9 8.5l9 5 9-5v2.4l-9 5-9-5v-2.4zm0 4.5l9 5 9-5v2.3l-9 5-9-5V16z"/>',
        trend: '<path d="M15 5h6v6h-2.2V8.6l-6.1 6.1-3.5-3.5-5.6 5.6L2 15.2l7.2-7.2 3.5 3.5 4.5-4.5H15V5z"/>',
        pyramid: '<polygon points="12,3.5 15.8,9 8.2,9"/><polygon points="7.4,10.5 16.6,10.5 18.8,14.5 5.2,14.5"/><polygon points="4.4,16 19.6,16 21.5,19.8 2.5,19.8"/>',
        flash: '<path d="M13.2 2L4.5 13.2h5.7L8.8 22l10.7-12h-5.8L15.4 2h-2.2z"/>',
        tripleFlash: '<path d="M7.2 4L3 11.5h3.2L5.2 18l5.8-7.2H7.8L9 4H7.2zm6.4 0l-4.2 7.5h3.2L11.6 18l5.8-7.2h-3.2L15.4 4h-1.8zm5.6 2.5L16.3 12h2.4l-.8 4.8L22 11.5h-2.4l.9-5h-1.3z"/>',
        flame: '<path d="M13.4 2.2c.4 2.1-.3 4-1.6 5.2-.9.8-1.2 1.9-.9 3-1.4-.6-2.1-1.9-2.1-3.4C6.4 8.8 5 11.5 5 14.3 5 18.4 8.2 21.5 12 21.5s7-3.1 7-7.2c0-4.4-2.4-8.9-5.6-12.1zm-1.4 16.5c-1.8 0-3.2-1.4-3.2-3.2 0-1.6 1-2.8 2.4-3.3.2 1.1.9 2 1.9 2.4-.1-1 .3-2.1 1.1-2.8.7 1 1 2.2 1 3.7 0 1.8-1.4 3.2-3.2 3.2z"/>',
        calendar: '<path d="M7 2v2H5a2 2 0 0 0-2 2v13a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2V6a2 2 0 0 0-2-2h-2V2h-2v2H9V2H7zm-2 7h14v10H5V9zm2.5 2.5v2.2h2.2v-2.2H7.5zm3.4 0v2.2h2.2v-2.2h-2.2zm3.4 0v2.2h2.2v-2.2h-2.2zm-6.8 3.4v2.2h2.2v-2.2H7.5zm3.4 0v2.2h2.2v-2.2h-2.2z"/>',
        comeback: '<path d="M12 5V2L7 6.5 12 11V8c3.3 0 6 2.7 6 6s-2.7 6-6 6-6-2.7-6-6H3.8c0 4.5 3.7 8.2 8.2 8.2s8.2-3.7 8.2-8.2S16.5 5 12 5z"/>',
        compass: '<path d="M12 2a10 10 0 1 0 0 20 10 10 0 0 0 0-20zm0 17.8A7.8 7.8 0 1 1 12 4.2a7.8 7.8 0 0 1 0 15.6z"/><polygon points="15.8,8.2 13.4,13.4 8.2,15.8 10.6,10.6"/>',
        pin: '<path d="M12 2.5c-4.1 0-7.5 3.3-7.5 7.4 0 5.4 7.5 11.6 7.5 11.6s7.5-6.2 7.5-11.6c0-4.1-3.4-7.4-7.5-7.4zm0 10.2a2.8 2.8 0 1 1 0-5.6 2.8 2.8 0 0 1 0 5.6z"/>',
        home: '<path d="M12 3.2L3 11h2.6v9h4.6v-5.5h3.6V20h4.6v-9H21L12 3.2z"/>',
        rope: '<path d="M12 3.2c-2.8 0-5 2-5 4.5 0 1.8 1.2 3.2 2.8 4.2-1.8 1.1-3.2 2.6-3.2 4.6 0 2.5 2.4 4.3 5.4 4.3s5.4-1.8 5.4-4.3c0-2-1.4-3.5-3.2-4.6 1.6-1 2.8-2.4 2.8-4.2 0-2.5-2.2-4.5-5-4.5zm0 2.4c1.3 0 2.4.9 2.4 2.1 0 1-.8 1.8-2.4 2.6-1.6-.8-2.4-1.6-2.4-2.6 0-1.2 1.1-2.1 2.4-2.1zm0 12.8c-1.5 0-2.8-.9-2.8-2.1 0-1.1.9-2 2.8-2.9 1.9.9 2.8 1.8 2.8 2.9 0 1.2-1.3 2.1-2.8 2.1z"/>',
        board: '<rect x="4" y="4" width="4.2" height="4.2" rx="1"/><rect x="9.9" y="4" width="4.2" height="4.2" rx="1"/><rect x="15.8" y="4" width="4.2" height="4.2" rx="1"/><rect x="4" y="9.9" width="4.2" height="4.2" rx="1"/><rect x="9.9" y="9.9" width="4.2" height="4.2" rx="1" opacity="0.45"/><rect x="15.8" y="9.9" width="4.2" height="4.2" rx="1"/><rect x="4" y="15.8" width="4.2" height="4.2" rx="1" opacity="0.45"/><rect x="9.9" y="15.8" width="4.2" height="4.2" rx="1"/><rect x="15.8" y="15.8" width="4.2" height="4.2" rx="1"/>',
        hangboard: '<path d="M3 7.5C3 6.1 4.1 5 5.5 5h13C19.9 5 21 6.1 21 7.5v9c0 1.4-1.1 2.5-2.5 2.5h-13C4.1 19 3 17.9 3 16.5v-9zm3 1.8v2.2h4.2V9.3H6zm7.8 0v2.2H18V9.3h-4.2zM6 13.8V16h3v-2.2H6zm4.5 0V16h3v-2.2h-3zm4.5 0V16h3v-2.2h-3z"/>',
        timer: '<path d="M9 2h6v2H9V2zm3 3a8 8 0 1 0 0 16 8 8 0 0 0 0-16zm0 13.8a5.8 5.8 0 1 1 0-11.6 5.8 5.8 0 0 1 0 11.6zm1-9.3h-2v4.6l3.4 2 1-1.7-2.4-1.4V9.5z"/>',
        sense: '<circle cx="12" cy="12" r="2.6"/><path d="M12 5.2a6.8 6.8 0 0 1 6.8 6.8h-2.1A4.7 4.7 0 0 0 12 7.3V5.2zm0 13.6a6.8 6.8 0 0 1-6.8-6.8h2.1A4.7 4.7 0 0 0 12 16.7v2.1z"/><path d="M12 2a10 10 0 0 1 10 10h-2.1A7.9 7.9 0 0 0 12 4.1V2zm0 20A10 10 0 0 1 2 12h2.1A7.9 7.9 0 0 0 12 19.9V22z" opacity="0.65"/>',
        trophy: '<path d="M18.5 5H17V3H7v2H5.5C4.1 5 3 6.1 3 7.5v1.3c0 2.4 1.8 4.4 4.2 4.8.7 1.4 2 2.4 3.6 2.8V19H7.5v2h9v-2h-3.3v-2.6c1.6-.4 2.9-1.4 3.6-2.8 2.4-.4 4.2-2.4 4.2-4.8V7.5C21 6.1 19.9 5 18.5 5zM5.2 8.8V7.5c0-.2.1-.3.3-.3H7v4.1c-1.1-.4-1.8-1.4-1.8-2.5zm13.6 0c0 1.1-.7 2.1-1.8 2.5V7.2h1.5c.2 0 .3.1.3.3v1.3z"/>',
        profile: '<path d="M12 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8zm0 2c-3.8 0-7.5 1.9-7.5 4.8V20h15v-1.2c0-2.9-3.7-4.8-7.5-4.8z"/>',
        friends: '<path d="M9 11a3.5 3.5 0 1 0 0-7 3.5 3.5 0 0 0 0 7zm7.5 1a2.8 2.8 0 1 0 0-5.6 2.8 2.8 0 0 0 0 5.6zM9 13c-3 0-6.5 1.5-6.5 4.2V19h13v-1.8C15.5 14.5 12 13 9 13zm7.5.8c-.6 0-1.2.1-1.8.3 1.4 1 2.3 2.3 2.3 3.9V19h4.5v-1.5c0-2.1-2.5-3.7-5-3.7z"/>',
    };

    const TIER_NAMES = {
        locked: 'Bloqueado',
        single: 'Único',
        t1: 'Nivel I · Caliza',
        t2: 'Nivel II · Terracota',
        t3: 'Nivel III · Ámbar',
        t4: 'Nivel IV · Obsidiana',
    };

    const TIER_PIPS = { locked: 0, single: 1, t1: 1, t2: 2, t3: 3, t4: 4 };

    function hexToRgb(hex) {
        const clean = String(hex || '#FF6B35').replace('#', '');
        if (clean.length !== 6) return [255, 107, 53];
        return [
            parseInt(clean.slice(0, 2), 16),
            parseInt(clean.slice(2, 4), 16),
            parseInt(clean.slice(4, 6), 16),
        ];
    }

    function mix(hex1, hex2, t) {
        const [r1, g1, b1] = hexToRgb(hex1);
        const [r2, g2, b2] = hexToRgb(hex2);
        const toHex = (v) => Math.round(v).toString(16).padStart(2, '0');
        return `#${toHex(r1 + (r2 - r1) * t)}${toHex(g1 + (g2 - g1) * t)}${toHex(b1 + (b2 - b1) * t)}`;
    }

    function getPalette(displayTier, accent) {
        if (displayTier === 'locked') {
            return {
                isLocked: true,
                field: '#F4F5F7',
                lug: '#E5E7EB',
                bevels: ['#E5E7EB', '#E5E7EB', '#DDE0E5', '#DDE0E5', '#D6DAE0', '#D1D5DB', '#D1D5DB'],
                hairline: '#CBD5E1',
                icon: '#9CA3AF',
                pillBg: '#E5E7EB',
                pillText: '#6B7280',
                pipFill: '#CBD5E1',
            };
        }
        if (displayTier === 'single') {
            return {
                isLocked: false,
                field: '#1A1A2E',
                lug: accent,
                bevels: [
                    mix(accent, '#FFFFFF', 0.25),
                    mix(accent, '#FFFFFF', 0.14),
                    accent,
                    mix(accent, '#0B0B12', 0.12),
                    mix(accent, '#0B0B12', 0.22),
                    mix(accent, '#0B0B12', 0.30),
                    mix(accent, '#0B0B12', 0.38),
                ],
                hairline: mix(accent, '#F6F1E7', 0.45),
                icon: '#F6F1E7',
                pillBg: accent,
                pillText: '#FFFFFF',
                pipFill: accent,
            };
        }
        if (displayTier === 't1') {
            return {
                isLocked: false,
                field: '#F6F1E7',
                lug: '#94A3B8',
                bevels: ['#E2E8F0', '#CBD5E1', '#B8C4D4', '#94A3B8', '#8292A7', '#708198', '#64748B'],
                hairline: accent,
                icon: '#1A1A2E',
                pillBg: '#1A1A2E',
                pillText: '#F6F1E7',
                pipFill: accent,
            };
        }
        if (displayTier === 't2') {
            return {
                isLocked: false,
                field: '#1E1A26',
                lug: '#D96B38',
                bevels: ['#F2986B', '#E57745', '#D26232', '#C25D2F', '#A84D24', '#91401D', '#7D3618'],
                hairline: '#F2986B',
                icon: '#F6F1E7',
                pillBg: '#C25D2F',
                pillText: '#FFFFFF',
                pipFill: '#FF6B35',
            };
        }
        if (displayTier === 't3') {
            return {
                isLocked: false,
                field: '#1A1A2E',
                lug: '#F5B301',
                bevels: ['#FDE068', '#FACC15', '#F5B301', '#E29B00', '#C98300', '#B36E00', '#995B00'],
                hairline: '#FDE068',
                icon: '#F5B301',
                pillBg: '#F5B301',
                pillText: '#1A1A2E',
                pipFill: '#F5B301',
            };
        }
        // t4: Obsidiana Chalkin
        return {
            isLocked: false,
            field: '#0B0B12',
            lug: '#FF6B35',
            bevels: ['#FF8559', '#FF6B35', '#2EC4B6', '#22A397', '#1E293B', '#161E2E', '#0F172A'],
            hairline: '#2EC4B6',
            icon: '#F6F1E7',
            pillBg: '#FF6B35',
            pillText: '#FFFFFF',
            pipFill: '#2EC4B6',
        };
    }

    function escapeText(value) {
        return String(value == null ? '' : value).replace(/[&<>"']/g, function (c) {
            return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c];
        });
    }

    const O = [[30, 22], [90, 22], [106, 44], [102, 98], [60, 128], [18, 98], [14, 44]];
    const I = [[35, 29], [85, 29], [98, 46.5], [94.5, 93.5], [60, 118.5], [25.5, 93.5], [22, 46.5]];
    const FACETS = [
        [O[0], O[1], I[1], I[0]],
        [O[6], O[0], I[0], I[6]],
        [O[1], O[2], I[2], I[1]],
        [O[5], O[6], I[6], I[5]],
        [O[2], O[3], I[3], I[2]],
        [O[4], O[5], I[5], I[4]],
        [O[3], O[4], I[4], I[3]],
    ];
    const pts = (arr) => arr.map((pt) => pt.join(',')).join(' ');
    const OUTER_PTS = pts(O);
    const INNER_PTS = pts(I);
    const FACET_PTS = FACETS.map(pts);

    function renderSvg(item, size) {
        const w = Number(size) || 88;
        const h = Math.round((w * 146) / 120);
        const displayTier = item.display_tier || 'locked';
        const color = /^#[0-9A-Fa-f]{6}$/.test(item.color || '') ? item.color : '#FF6B35';
        const pill = item.pill ? escapeText(item.pill) : '';
        const iconMarkup = ICON_PATHS[item.icon] || ICON_PATHS.carabiner;
        const p = getPalette(displayTier, color);
        const pips = TIER_PIPS[displayTier] || 0;
        const showPill = Boolean(pill);

        let pipsHtml = '';
        if (!p.isLocked && pips > 0) {
            const spacing = 11;
            const startX = 60 - ((pips - 1) * spacing) / 2;
            for (let idx = 0; idx < pips; idx++) {
                const cx = startX + idx * spacing;
                const cy = 138.5;
                pipsHtml += `<polygon points="${cx},${cy - 3.5} ${cx + 3.5},${cy} ${cx},${cy + 3.5} ${cx - 3.5},${cy}" fill="${p.pipFill}"/>`;
            }
        }

        const iconY = showPill ? 41 : 48;
        const iconScale = showPill ? 1.8 : 2.05;
        const iconX = (60 - 12 * iconScale).toFixed(1);

        const bevelMarkup = p.isLocked
            ? `<polygon points="${OUTER_PTS}" fill="#F9FAFB" stroke="#CBD5E1" stroke-width="1.6" stroke-dasharray="5 3"/>`
            : FACET_PTS.map((fp, idx) => `<polygon points="${fp}" fill="${p.bevels[idx]}"/>`).join('');

        return (
            `<svg viewBox="0 0 120 146" width="${w}" height="${h}" xmlns="http://www.w3.org/2000/svg" aria-hidden="true" style="display:block;flex:0 0 auto;">` +
            `<path fill-rule="evenodd" d="M44 23 L47.5 9.5 Q49.2 4 55.5 4 L64.5 4 Q70.8 4 72.5 9.5 L76 23 Z M52.5 16.5 L54 11.5 Q55 9 60 9 Q65 9 66 11.5 L67.5 16.5 Q68 19 64.8 19 L55.2 19 Q52 19 52.5 16.5 Z" fill="${p.lug}"${p.isLocked ? ' stroke="#CBD5E1" stroke-width="1.2" stroke-dasharray="3 2"' : ''}/>` +
            bevelMarkup +
            `<polygon points="${INNER_PTS}" fill="${p.field}"/>` +
            `<path d="M92.5 55 L94.5 47.5 L83.5 32.5 L36.5 32.5 L25.5 47.5 L28.5 91.5 L60 114.2 L91.5 91.5 L92.8 75" fill="none" stroke="${p.hairline}" stroke-width="1.1" opacity="${p.isLocked ? '0.5' : '0.7'}" stroke-linecap="round" stroke-linejoin="round"/>` +
            `<circle cx="93.2" cy="65" r="2.1" fill="${p.isLocked ? '#CBD5E1' : color}"/>` +
            `<g transform="translate(${iconX}, ${iconY}) scale(${iconScale})" fill="${p.icon}" opacity="${p.isLocked ? '0.55' : '1'}">${iconMarkup}</g>` +
            (showPill
                ? `<polygon points="41,88 79,88 83,96.5 79,105 41,105 37,96.5" fill="${p.pillBg}"/>` +
                  `<text x="60" y="101" text-anchor="middle" fill="${p.pillText}" font-family="-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,sans-serif" font-weight="800" font-size="13" letter-spacing="-0.3">${pill}</text>`
                : '') +
            pipsHtml +
            `</svg>`
        );
    }

    function formatDate(isoStr) {
        if (!isoStr) return '';
        try {
            const normalized = isoStr.endsWith('Z') || isoStr.includes('+') ? isoStr : isoStr + 'Z';
            const d = new Date(normalized);
            return d.toLocaleDateString('es-ES', { day: 'numeric', month: 'short', year: 'numeric' });
        } catch (e) {
            return String(isoStr).slice(0, 10);
        }
    }

    function tierLabel(displayTier) {
        return TIER_NAMES[displayTier] || '';
    }

    window.Medals = { renderSvg, formatDate, tierLabel, ICON_PATHS };
})();

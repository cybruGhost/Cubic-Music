/**
 * iTune Scroll, Parallax, Custom Cursor, Lumas ScrollStack & Middle Engine
 * - Desktop (>= 768px & fine pointer): Lenis (lerp: 0.08, smoothWheel: true)
 * - Mobile / Touch (< 768px or coarse pointer): Native hardware touch momentum
 * - Powers: Lumas Pill Header, Custom Cursor Ring, ScrollStack Vertical Deck,
 *           Uniform Scroll Card Motion below, Manifesto Skew, Sticky Pillars, FAQ
 */
(() => {
  'use strict';

  const prefersReduced = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
  const isMobileViewport = () =>
    window.innerWidth < 768 || window.matchMedia('(pointer: coarse)').matches;

  const docRoot = document.documentElement;
  const masthead = document.querySelector('.masthead');
  const heroParallax = document.querySelector('.device-frame');
  if (heroParallax) {
    heroParallax.classList.add('itune-hero-parallax');
  }

  const parallaxTargets = Array.from(document.querySelectorAll('.itune-parallax'));
  const curtainMount = document.querySelector('.site-footer-curtain-mount');
  const curtainSpacer = document.querySelector('.site-footer-curtain-spacer');

  const manifestoBand = document.querySelector('.manifesto-band');
  const manifestoRowOne = document.querySelector('.manifesto-row--one');
  const manifestoRowTwo = document.querySelector('.manifesto-row--two');
  let scrollCards = Array.from(document.querySelectorAll('[data-scroll-card]'));
  let mobileCardObserver = null;

  function setupMobileCardObserver() {
    if (prefersReduced) return;
    if (!isMobileViewport() || !('IntersectionObserver' in window)) {
      if (mobileCardObserver) {
        mobileCardObserver.disconnect();
        mobileCardObserver = null;
      }
      scrollCards.forEach((card) => {
        card.classList.remove('is-mobile-anim', 'is-inview');
      });
      return;
    }

    if (mobileCardObserver) mobileCardObserver.disconnect();
    mobileCardObserver = new IntersectionObserver(
      (entries) => {
        for (const entry of entries) {
          if (!entry.isIntersecting) continue;
          entry.target.classList.add('is-inview');
          mobileCardObserver.unobserve(entry.target);
        }
      },
      { rootMargin: '0px 0px -3% 0px', threshold: 0.02 }
    );

    const vh = window.innerHeight || 800;
    scrollCards.forEach((card) => {
      card.style.removeProperty('--sc-y');
      card.style.removeProperty('--sc-scale');
      card.style.removeProperty('--sc-opacity');
      // Keep items inside horizontal shelves always visible when swiping horizontally on mobile
      if (card.closest('.yt-songs-grid, .yt-albums-grid, .yt-artists-grid, .yt-videos-grid')) {
        card.classList.remove('is-mobile-anim', 'is-inview');
        return;
      }
      if (card.classList.contains('is-inview')) return;
      const rect = card.getBoundingClientRect();
      if (rect.top < vh * 0.96) {
        card.classList.add('is-mobile-anim', 'is-inview');
      } else {
        card.classList.add('is-mobile-anim');
        mobileCardObserver.observe(card);
      }
    });
  }

  function refreshScrollCards() {
    scrollCards = Array.from(document.querySelectorAll('[data-scroll-card]'));
    setupMobileCardObserver();
    if (!isMobileViewport()) updateScrollEffects();
  }
  window.__refreshScrollCards = refreshScrollCards;

  let lenis = null;
  let rafId = 0;
  let lastScrollY = window.scrollY || 0;
  let manifestoSkew = 0;

  // ========================================================
  // 0. Lumas Precision Dot + Spring Ring Cursor
  // ========================================================
  function initCustomCursor() {
    if (prefersReduced) return;
    if (!window.matchMedia('(pointer: fine)').matches) return;

    const cursorWrap = document.querySelector('.lumas-cursor');
    const dot = document.querySelector('.lumas-cursor-dot');
    const ring = document.querySelector('.lumas-cursor-ring');
    if (!cursorWrap || !dot || !ring) return;

    let targetX = -100;
    let targetY = -100;
    let ringX = -100;
    let ringY = -100;
    let cursorRaf = 0;

    function tickCursor() {
      ringX += (targetX - ringX) * 0.22;
      ringY += (targetY - ringY) * 0.22;
      ring.style.transform = `translate3d(${ringX.toFixed(1)}px, ${ringY.toFixed(1)}px, 0) translate(-50%, -50%)`;

      if (Math.abs(targetX - ringX) > 0.25 || Math.abs(targetY - ringY) > 0.25) {
        cursorRaf = requestAnimationFrame(tickCursor);
      } else {
        cursorRaf = 0;
      }
    }

    window.addEventListener(
      'mousemove',
      (e) => {
        targetX = e.clientX;
        targetY = e.clientY;
        dot.style.transform = `translate3d(${targetX}px, ${targetY}px, 0) translate(-50%, -50%)`;
        if (!cursorWrap.classList.contains('is-visible')) {
          ringX = targetX;
          ringY = targetY;
          cursorWrap.classList.add('is-visible');
        }
        const hoverTarget =
          e.target && e.target.closest
            ? e.target.closest('a, button, [role="tab"], .scroll-stack-card, [data-cursor="expand"], [data-scroll-card]')
            : null;
        cursorWrap.classList.toggle('is-expanded', Boolean(hoverTarget));
        if (!cursorRaf) cursorRaf = requestAnimationFrame(tickCursor);
      },
      { passive: true }
    );

    document.addEventListener('mouseleave', () => {
      cursorWrap.classList.remove('is-visible');
    });
  }

  // ========================================================
  // 1. Lumas ScrollStack Vertical Deck (exact React Bits geometry)
  // ========================================================
  let updateScrollStack = null;

  function initScrollStack() {
    const stackRoot = document.querySelector('[data-scroll-stack]');
    if (!stackRoot) return;
    const inner = stackRoot.querySelector('.scroll-stack__inner');
    const endSpacer = stackRoot.querySelector('.scroll-stack__end');
    const slots = inner ? Array.from(inner.querySelectorAll('.scroll-stack__slot')) : [];
    if (!inner || !endSpacer || !slots.length) return;

    const cfg = {
      itemDistance: 96,
      itemStackDistance: 24,
      stackPositionRatio: 0.16,
      itemScale: 0.045,
      baseScale: 0.84,
      dimAmount: 0.18,
      tiltAmount: 2.8,
      rotationAmount: 1.1,
      holdDistance: 180,
    };

    endSpacer.style.height = `${cfg.holdDistance}px`;

    let cachedHeights = slots.map((s) => s.offsetHeight);

    function applySpacing() {
      const mobile = window.innerWidth < 768;
      const stackOffset = mobile ? 14 : cfg.itemStackDistance;
      const dist = mobile ? 44 : cfg.itemDistance;
      const viewHeight = window.innerHeight;
      const stackTop = viewHeight * (mobile ? 0.12 : cfg.stackPositionRatio);

      slots.forEach((slot, i) => {
        slot.style.top = `${Math.round(stackTop + i * stackOffset)}px`;
        slot.style.marginBottom = i < slots.length - 1 ? `${dist}px` : '0px';
      });
      cachedHeights = slots.map((s) => s.offsetHeight);
    }

    updateScrollStack = function () {
      const viewHeight = window.innerHeight;
      const viewWidth = window.innerWidth;
      const mobile = viewWidth < 768;
      const stackTop = viewHeight * (mobile ? 0.12 : cfg.stackPositionRatio);
      const stackOffset = mobile ? 14 : cfg.itemStackDistance;

      if (prefersReduced) {
        slots.forEach((slot) => {
          const card = slot.firstElementChild;
          if (!card) return;
          card.style.transform = '';
          card.style.setProperty('--scroll-stack-dim', '0');
        });
        return;
      }

      const heights = cachedHeights;
      const tops = slots.map((s) => s.getBoundingClientRect().top);
      const depths = slots.map(() => 0);

      for (let j = 1; j < slots.length; j++) {
        const pinBefore = stackTop + (j - 1) * stackOffset;
        const start = pinBefore + heights[j - 1];
        const span = Math.max(1, start - pinBefore - stackOffset);
        const cover = Math.min(1, Math.max(0, (start - tops[j]) / span));
        for (let i = 0; i < j; i++) depths[i] += cover;
      }

      slots.forEach((slot, i) => {
        const card = slot.firstElementChild;
        if (!card) return;
        const depth = depths[i];
        const lean = Math.min(depth, 1);
        const scale = Math.max(cfg.baseScale, 1 - depth * cfg.itemScale);
        const tilt = mobile ? 0 : -lean * cfg.tiltAmount;
        const turn = mobile ? 0 : lean * cfg.rotationAmount * (i % 2 ? -1 : 1);
        const dim = 1 - Math.pow(1 - cfg.dimAmount, depth);

        if (depth < 0.001) {
          card.style.transform = '';
        } else {
          card.style.transform = `translate3d(0, 0, 0) scale(${scale.toFixed(4)}) rotateX(${tilt.toFixed(2)}deg) rotate(${turn.toFixed(2)}deg)`;
        }
        card.style.setProperty('--scroll-stack-dim', dim.toFixed(3));
      });
    };

    applySpacing();
    updateScrollStack();
    let lastStackWidth = window.innerWidth;
    window.addEventListener(
      'resize',
      () => {
        const w = window.innerWidth;
        if (w === lastStackWidth) return;
        lastStackWidth = w;
        applySpacing();
        if (updateScrollStack) updateScrollStack();
      },
      { passive: true }
    );
  }

  // ========================================================
  // 2. Smooth Anchor Scrolling & Sticky Header Toggle
  // ========================================================

  // ========================================================
  // 3. Sticky Pillars Scroll-Sync & FAQ Grid Accordion
  // ========================================================
  function initMiddleInteractions() {
    const pillarCards = Array.from(document.querySelectorAll('.pillar-card'));
    const hudBars = Array.from(document.querySelectorAll('.pillar-hud-bar'));
    const hudCounter = document.querySelector('.pillar-hud-counter');
    const hudMetric = document.querySelector('.pillar-hud-metric');
    const hudTitle = document.querySelector('.pillar-hud-title');
    const hudTags = document.querySelector('.pillar-hud-tags');

    function setActivePillar(idx) {
      if (!pillarCards.length) return;
      const clamped = Math.max(0, Math.min(pillarCards.length - 1, idx));
      const card = pillarCards[clamped];

      pillarCards.forEach((c, i) => c.classList.toggle('is-active', i === clamped));
      hudBars.forEach((b, i) => b.classList.toggle('is-active', i === clamped));

      if (hudCounter) {
        hudCounter.textContent = `Pillar ${String(clamped + 1).padStart(2, '0')} / ${String(
          pillarCards.length
        ).padStart(2, '0')}`;
      }
      if (hudMetric && card.dataset.metric) hudMetric.textContent = card.dataset.metric;
      if (hudTitle && card.dataset.title) hudTitle.textContent = card.dataset.title;
      if (hudTags && card.dataset.tags) {
        const list = card.dataset.tags.split('|').filter(Boolean);
        hudTags.innerHTML = '';
        list.forEach((label) => {
          const span = document.createElement('span');
          span.className = 'pillar-hud-tag';
          span.textContent = label;
          hudTags.appendChild(span);
        });
      }
    }

    if (pillarCards.length) {
      pillarCards.forEach((card, idx) => {
        card.addEventListener('click', () => setActivePillar(idx));
      });
      hudBars.forEach((bar, idx) => {
        bar.addEventListener('click', () => {
          setActivePillar(idx);
          const card = pillarCards[idx];
          if (card) {
            if (lenis) lenis.scrollTo(card, { offset: -110 });
            else card.scrollIntoView({ behavior: 'smooth', block: 'center' });
          }
        });
      });

      if ('IntersectionObserver' in window) {
        const pillarObserver = new IntersectionObserver(
          (entries) => {
            for (const entry of entries) {
              if (!entry.isIntersecting) continue;
              const idx = pillarCards.indexOf(entry.target);
              if (idx !== -1) setActivePillar(idx);
            }
          },
          { rootMargin: '-38% 0px -46% 0px', threshold: 0 }
        );
        pillarCards.forEach((c) => pillarObserver.observe(c));
      }
      setActivePillar(0);
    }

    const faqItems = Array.from(document.querySelectorAll('.faq-item'));
    faqItems.forEach((item) => {
      const btn = item.querySelector('.faq-trigger');
      if (!btn) return;
      btn.addEventListener('click', () => {
        const isOpen = item.getAttribute('data-open') === 'true';
        faqItems.forEach((other) => {
          other.setAttribute('data-open', 'false');
          const ob = other.querySelector('.faq-trigger');
          if (ob) ob.setAttribute('aria-expanded', 'false');
        });
        if (!isOpen) {
          item.setAttribute('data-open', 'true');
          btn.setAttribute('aria-expanded', 'true');
        }
      });
    });
  }

  // ========================================================
  // 4. Unified Scroll Effects Loop (Hero, Pill Bar, ScrollStack,
  //    Uniform Card Motion Below, Manifesto Skew, Footer Curtain)
  // ========================================================
  function updateScrollEffects() {
    const scrollY = window.scrollY || window.pageYOffset || 0;
    const vh = window.innerHeight;
    const vw = window.innerWidth;
    const velocity = scrollY - lastScrollY;
    lastScrollY = scrollY;

    if (masthead) {
      masthead.classList.toggle('is-sticky', scrollY > 70);
    }

    if (updateScrollStack) {
      updateScrollStack();
    }

    if (prefersReduced) return;

    const isMobile = isMobileViewport();

    // On mobile/touch: keep scroll loop ultra-lightweight (sticky header + cached ScrollStack only;
    // cards below animate once via IntersectionObserver so touch momentum stays 60/120fps)
    if (isMobile) {
      return;
    }

    // Hero fade/blur (desktop)
    const heroProgress = Math.min(Math.max(scrollY / 360, 0), 1);
    docRoot.style.setProperty('--hw-hero-progress', heroProgress.toFixed(3));
    docRoot.style.setProperty('--py-bg', `${(scrollY * 0.12).toFixed(1)}px`);

    if (heroParallax) {
      const heroOffset = Math.min(Math.max(scrollY * 0.12, 0), 180);
      heroParallax.style.setProperty('--py-hero', `${heroOffset.toFixed(1)}px`);
    }

    // Section aperture parallax (desktop)
    if (parallaxTargets.length > 0) {
      const vCenter = vh / 2;
      for (let i = 0; i < parallaxTargets.length; i++) {
        const el = parallaxTargets[i];
        const rect = el.getBoundingClientRect();
        if (rect.bottom > -120 && rect.top < vh + 120) {
          const elCenter = rect.top + rect.height / 2;
          const speed = parseFloat(el.getAttribute('data-parallax-speed') || '0.12');
          el.style.setProperty('--py-parallax', `${((elCenter - vCenter) * speed).toFixed(1)}px`);
        }
      }
    }

    // Manifesto velocity skew (desktop)
    if (manifestoBand && manifestoRowOne && manifestoRowTwo) {
      const rect = manifestoBand.getBoundingClientRect();
      if (rect.bottom > -80 && rect.top < vh + 80) {
        const progress = Math.min(Math.max((vh - rect.top) / (vh + rect.height), 0), 1);
        const shiftOne = 4 - progress * 24;
        const shiftTwo = -20 + progress * 24;
        const targetSkew = Math.max(-4.5, Math.min(4.5, -velocity * 0.12));
        manifestoSkew += (targetSkew - manifestoSkew) * 0.25;
        manifestoRowOne.style.transform = `translate3d(${shiftOne.toFixed(2)}%, 0, 0) skewX(${manifestoSkew.toFixed(2)}deg)`;
        manifestoRowTwo.style.transform = `translate3d(${shiftTwo.toFixed(2)}%, 0, 0) skewX(${(-manifestoSkew).toFixed(2)}deg)`;
      }
    }

    // Desktop-only continuous scroll scrub on cards below ScrollStack
    if (scrollCards.length > 0) {
      const desktop = vw >= 992;
      for (let i = 0; i < scrollCards.length; i++) {
        const card = scrollCards[i];
        const rect = card.getBoundingClientRect();
        if (rect.bottom < -140 || rect.top > vh + 140) continue;

        const cardIdx = parseInt(card.getAttribute('data-card-index') || String(i), 10);
        const cascadeDelay = Math.min(0.24, (cardIdx % 5) * 0.045);
        const rawEnter = (vh - rect.top) / Math.max(180, vh * 0.44);
        const enter = Math.min(1, Math.max(0, (rawEnter - cascadeDelay) / (1 - cascadeDelay)));
        const eased = 1 - Math.pow(1 - enter, 2.2);
        const baseLift = (1 - eased) * 24;
        const parallaxShift = desktop
          ? ((rect.top + rect.height / 2 - vh / 2) / vh) * (cardIdx % 2 === 0 ? -10 : 10)
          : 0;
        const scale = 0.95 + eased * 0.05;
        const opacity = 0.62 + eased * 0.38;

        card.style.setProperty('--sc-y', `${(baseLift + parallaxShift).toFixed(1)}px`);
        card.style.setProperty('--sc-scale', scale.toFixed(4));
        card.style.setProperty('--sc-opacity', opacity.toFixed(3));
      }
    }

    // Cobalt Curtain Footer Lift (desktop > 768px)
    if (curtainMount && curtainSpacer && vw > 768) {
      const spacerRect = curtainSpacer.getBoundingClientRect();
      const distance = vh - spacerRect.top;
      const progress = Math.min(Math.max(distance / spacerRect.height, 0), 1);
      curtainMount.style.setProperty('--itune-footer-lift', `${((1 - progress) * 200).toFixed(1)}px`);
      curtainMount.style.setProperty('--itune-footer-opacity', progress.toFixed(3));
      curtainMount.style.setProperty('--itune-footer-pe', progress > 0.85 ? 'auto' : 'none');
    }
  }

  let ticking = false;
  function onNativeScroll() {
    if (ticking) return;
    ticking = true;
    requestAnimationFrame(() => {
      ticking = false;
      updateScrollEffects();
    });
  }

  function startDesktopLenis() {
    if (prefersReduced || lenis || typeof window.Lenis === 'undefined') return;

    lenis = new window.Lenis({
      lerp: 0.08,
      smoothWheel: true,
      wheelMultiplier: 0.9,
      touchMultiplier: 1.4,
      orientation: 'vertical',
      gestureOrientation: 'vertical',
      infinite: false,
    });

    window.__lenis = lenis;
    lenis.on('scroll', updateScrollEffects);

    function raf(time) {
      if (!lenis) return;
      lenis.raf(time);
      rafId = requestAnimationFrame(raf);
    }
    rafId = requestAnimationFrame(raf);
  }

  function stopLenis() {
    if (rafId) {
      cancelAnimationFrame(rafId);
      rafId = 0;
    }
    if (lenis) {
      lenis.destroy();
      lenis = null;
    }
    window.__lenis = null;
  }

  function syncScrollEngine() {
    if (prefersReduced || isMobileViewport()) {
      stopLenis();
      window.removeEventListener('scroll', onNativeScroll);
      window.addEventListener('scroll', onNativeScroll, { passive: true });
    } else {
      window.removeEventListener('scroll', onNativeScroll);
      startDesktopLenis();
      if (!lenis) {
        window.addEventListener('scroll', onNativeScroll, { passive: true });
      }
    }
    setupMobileCardObserver();
    updateScrollEffects();
  }

  initCustomCursor();
  initScrollStack();
  initMiddleInteractions();
  syncScrollEngine();

  let resizeTimer = null;
  let lastViewportWidth = window.innerWidth;
  window.addEventListener(
    'resize',
    () => {
      // Ignore mobile browser URL-bar height changes while scrolling
      const currentW = window.innerWidth;
      if (currentW === lastViewportWidth) return;
      lastViewportWidth = currentW;
      clearTimeout(resizeTimer);
      resizeTimer = setTimeout(syncScrollEngine, 140);
      updateScrollEffects();
    },
    { passive: true }
  );
  document.addEventListener('DOMContentLoaded', () => {
    updateScrollEffects();
  });

  // Smooth anchor scrolling (Lumas desktop Lenis vs native mobile momentum)
  document.addEventListener('click', (e) => {
    if (e.defaultPrevented) return;
    const anchor = e.target.closest('a[href^="#"]');
    if (!anchor) return;

    const hash = anchor.getAttribute('href');
    if (!hash || hash.length <= 1) return;

    const target = document.querySelector(hash);
    if (!target) return;

    e.preventDefault();
    if (lenis) {
      lenis.scrollTo(target, { offset: hash === '#top' ? 0 : -76 });
    } else {
      const top =
        hash === '#top'
          ? 0
          : Math.max(0, target.getBoundingClientRect().top + window.scrollY - 64);
      window.scrollTo({ top, behavior: 'smooth' });
    }
    try {
      history.pushState(null, '', hash);
    } catch (_) {}
  });

  // Modal Observer: Pause Lenis when any modal or dialog is open
  const bodyObserver = new MutationObserver(() => {
    const hasActiveModal = document.querySelector(
      '.release-modal-backdrop, [role="dialog"][aria-modal="true"]'
    );
    if (lenis) {
      if (hasActiveModal) lenis.stop();
      else lenis.start();
    }
  });
  if (document.body) {
    bodyObserver.observe(document.body, { childList: true, subtree: true });
  }
})();

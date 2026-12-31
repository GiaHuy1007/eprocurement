import {
  useCallback,
  useEffect,
  useRef,
  useState,
  type MouseEvent,
  type TouchEvent,
} from 'react';
import { Link } from 'react-router-dom';
import {
  Building2,
  ChevronLeft,
  ChevronRight,
  History,
  Lock,
  Menu,
  Package,
  ShieldCheck,
  X,
} from 'lucide-react';

type HeroCta =
  | { label: string; to: string; href?: never }
  | { label: string; href: string; to?: never };

interface HeroSlide {
  image: string;
  alt: string;
  badge: string;
  title: string;
  description: string;
  primaryCta: HeroCta;
  secondaryCta: HeroCta;
}

const HERO_SLIDES: HeroSlide[] = [
  {
    image: '/banners/hero-slide-1.jpg',
    alt: 'Trung tâm điều hành chuỗi cung ứng và hậu cần hiện đại',
    badge: 'Nền tảng thu mua B2B',
    title: 'Số hóa trọn quy trình thu mua B2B — minh bạch và bảo mật',
    description:
      'Kết nối Doanh nghiệp mua (Buyer) và Nhà cung cấp (Supplier) trên một nền tảng thống nhất, từ bước tạo RFQ, nhận báo giá kín đến phê duyệt và phát hành PO.',
    primaryCta: { label: 'Đăng ký Buyer', to: '/register?role=buyer' },
    secondaryCta: { label: 'Đăng ký Supplier', to: '/register?role=supplier' },
  },
  {
    image: '/banners/hero-slide-2.jpg',
    alt: 'Không gian kiến trúc doanh nghiệp kính hiện đại biểu trưng cho bảo mật',
    badge: 'Bảo mật & Phân quyền',
    title: 'Báo giá kín tuyệt đối, phân quyền 3 vai trò rành mạch',
    description:
      'Mỗi Supplier chỉ xem RFQ được mời và báo giá của chính mình. Tài khoản doanh nghiệp phải được Admin xác minh trước khi truy cập dữ liệu nghiệp vụ.',
    primaryCta: { label: 'Xem lợi ích bảo mật', href: '#loi-ich' },
    secondaryCta: { label: 'Đăng nhập hệ thống', to: '/login' },
  },
  {
    image: '/banners/hero-slide-3.jpg',
    alt: 'Hệ thống kệ kho công nghiệp và thùng carton gọn gàng',
    badge: 'Phê duyệt & Đơn hàng',
    title: 'So sánh báo giá trực quan, phát hành và theo dõi PO tập trung',
    description:
      'Đối chiếu đơn giá, thời gian giao hàng và điều khoản thanh toán rõ ràng, lưu vết đầy đủ từ trình duyệt nội bộ đến khi hoàn tất đơn hàng.',
    primaryCta: { label: 'Xem quy trình 4 bước', href: '#quy-trinh' },
    secondaryCta: { label: 'Hướng dẫn bắt đầu', href: '#huong-dan' },
  },
];

const AUTO_SLIDE_INTERVAL_MS = 5000;
const SLIDE_TRANSITION_MS = 850;
const SWIPE_THRESHOLD_PX = 40;

const EXTENDED_SLIDES: Array<{
  slide: HeroSlide;
  originalIndex: number;
  isClone: boolean;
  key: string;
}> = [
  {
    slide: HERO_SLIDES[HERO_SLIDES.length - 1],
    originalIndex: HERO_SLIDES.length - 1,
    isClone: true,
    key: 'clone-start',
  },
  ...HERO_SLIDES.map((slide, i) => ({
    slide,
    originalIndex: i,
    isClone: false,
    key: slide.image,
  })),
  {
    slide: HERO_SLIDES[0],
    originalIndex: 0,
    isClone: true,
    key: 'clone-end',
  },
];

function easeInOutCubic(t: number): number {
  return t < 0.5 ? 4 * t * t * t : 1 - Math.pow(-2 * t + 2, 3) / 2;
}

const NAV_ITEMS = [
  { href: '#quy-trinh', label: 'Quy trình' },
  { href: '#loi-ich', label: 'Lợi ích' },
  { href: '#huong-dan', label: 'Hướng dẫn' },
  { href: '#ho-tro', label: 'Hỗ trợ' },
];

const WORKFLOW_STEPS = [
  {
    step: '01',
    title: 'Tạo RFQ',
    description:
      'Thiết lập danh mục hàng hóa, thông số kỹ thuật, số lượng và thời hạn nhận báo giá.',
  },
  {
    step: '02',
    title: 'Mời nhà cung cấp',
    description:
      'Gửi thư mời báo giá riêng tư tới các nhà cung cấp đã được Admin xác minh năng lực.',
  },
  {
    step: '03',
    title: 'So sánh báo giá',
    description:
      'Tổng hợp các báo giá kín để đối chiếu đơn giá, thời gian giao hàng và điều khoản thanh toán.',
  },
  {
    step: '04',
    title: 'Phê duyệt & Phát hành PO',
    description:
      'Trình duyệt nội bộ theo phân quyền và phát hành đơn đặt hàng (PO) tới nhà cung cấp được chọn.',
  },
];

const TRUST_PILLARS = [
  {
    icon: Lock,
    title: 'Bảo mật báo giá kín',
    description:
      'Thông tin báo giá của từng nhà cung cấp được tách biệt hoàn toàn, không để đối thủ xem chéo dữ liệu.',
  },
  {
    icon: ShieldCheck,
    title: 'Phân quyền 3 vai trò rõ ràng',
    description:
      'Tách biệt rành mạch quyền hạn giữa Doanh nghiệp Mua (Buyer), Nhà cung cấp (Supplier) và Quản trị viên (Admin).',
  },
  {
    icon: History,
    title: 'Truy vết lịch sử minh bạch',
    description:
      'Mọi thao tác duyệt tài khoản, phát hành RFQ, gửi báo giá, phê duyệt và tạo PO đều được ghi nhận.',
  },
];

const QUICK_GUIDE = [
  {
    step: '1',
    title: 'Đăng ký & chờ xác minh',
    description:
      'Doanh nghiệp Buyer hoặc Supplier hoàn tất hồ sơ đăng ký. Tài khoản ở trạng thái Chờ xác minh cho tới khi Admin phê duyệt.',
  },
  {
    step: '2',
    title: 'Mời tham gia & báo giá riêng',
    description:
      'Buyer tạo RFQ riêng tư và mời nhà cung cấp phù hợp. Mỗi Supplier chỉ xem RFQ được mời và gửi báo giá bảo mật qua biểu mẫu.',
  },
  {
    step: '3',
    title: 'Phê duyệt & theo dõi PO',
    description:
      'Buyer so sánh báo giá, trình người có thẩm quyền phê duyệt và phát hành PO. Hai bên theo dõi trạng thái đơn hàng tập trung.',
  },
];

export default function LandingPage() {
  const [menuOpen, setMenuOpen] = useState(false);
  const [trackIndex, setTrackIndex] = useState(1);
  const [isTransitioning, setIsTransitioning] = useState(true);
  const [isPaused, setIsPaused] = useState(false);
  const [isDocumentHidden, setIsDocumentHidden] = useState(
    () => typeof document !== 'undefined' && document.hidden,
  );
  const touchStartXRef = useRef<number | null>(null);
  const headerBarRef = useRef<HTMLDivElement | null>(null);
  const scrollCleanupRef = useRef<(() => void) | null>(null);

  const slideCount = HERO_SLIDES.length;
  const activeSlide = (((trackIndex - 1) % slideCount) + slideCount) % slideCount;

  const scrollToSection = useCallback((hash: string) => {
    const id = hash.replace(/^#/, '');
    if (!id) {
      return;
    }
    const target = document.getElementById(id);
    if (!target) {
      return;
    }

    scrollCleanupRef.current?.();

    const headerHeight = headerBarRef.current?.getBoundingClientRect().height ?? 72;
    const maxScrollY = Math.max(
      0,
      document.documentElement.scrollHeight - window.innerHeight,
    );
    const rawTargetY = target.getBoundingClientRect().top + window.scrollY - headerHeight;
    const targetY = Math.max(0, Math.min(rawTargetY, maxScrollY));

    window.history.replaceState(null, '', `#${id}`);

    const startY = window.scrollY;
    const distance = targetY - startY;
    if (Math.abs(distance) < 2) {
      return;
    }

    const duration = Math.min(900, Math.max(450, Math.abs(distance) * 0.45));
    const startTime = performance.now();
    let rafId = 0;

    const cleanup = () => {
      if (rafId) {
        window.cancelAnimationFrame(rafId);
        rafId = 0;
      }
      window.removeEventListener('wheel', cleanup);
      window.removeEventListener('touchstart', cleanup);
      window.removeEventListener('mousedown', cleanup);
      window.removeEventListener('keydown', cleanup);
      if (scrollCleanupRef.current === cleanup) {
        scrollCleanupRef.current = null;
      }
    };

    window.addEventListener('wheel', cleanup, { passive: true });
    window.addEventListener('touchstart', cleanup, { passive: true });
    window.addEventListener('mousedown', cleanup, { passive: true });
    window.addEventListener('keydown', cleanup, { passive: true });
    scrollCleanupRef.current = cleanup;

    const step = (now: number) => {
      const elapsed = now - startTime;
      const progress = Math.min(1, elapsed / duration);
      window.scrollTo({
        top: startY + distance * easeInOutCubic(progress),
        behavior: 'instant',
      });
      if (progress < 1) {
        rafId = window.requestAnimationFrame(step);
      } else {
        cleanup();
      }
    };

    rafId = window.requestAnimationFrame(step);
  }, []);

  const handleAnchorClick = (e: MouseEvent<HTMLAnchorElement>, href: string) => {
    if (!href.startsWith('#')) {
      return;
    }
    e.preventDefault();
    setMenuOpen(false);
    scrollToSection(href);
  };

  useEffect(() => {
    const initialHash = window.location.hash;
    let rafId = 0;
    if (initialHash) {
      rafId = window.requestAnimationFrame(() => {
        scrollToSection(initialHash);
      });
    }
    return () => {
      if (rafId) {
        window.cancelAnimationFrame(rafId);
      }
      scrollCleanupRef.current?.();
    };
  }, [scrollToSection]);

  useEffect(() => {
    const onVisibilityChange = () => setIsDocumentHidden(document.hidden);
    document.addEventListener('visibilitychange', onVisibilityChange);
    return () => document.removeEventListener('visibilitychange', onVisibilityChange);
  }, []);

  const snapIfClone = useCallback(() => {
    if (trackIndex === 0) {
      setIsTransitioning(false);
      setTrackIndex(slideCount);
    } else if (trackIndex === slideCount + 1) {
      setIsTransitioning(false);
      setTrackIndex(1);
    }
  }, [trackIndex, slideCount]);

  useEffect(() => {
    if (trackIndex !== 0 && trackIndex !== slideCount + 1) {
      return;
    }
    const timer = window.setTimeout(snapIfClone, SLIDE_TRANSITION_MS + 100);
    return () => window.clearTimeout(timer);
  }, [trackIndex, slideCount, snapIfClone]);

  useEffect(() => {
    if (isTransitioning) {
      return;
    }
    let raf2 = 0;
    const raf1 = window.requestAnimationFrame(() => {
      raf2 = window.requestAnimationFrame(() => {
        setIsTransitioning(true);
      });
    });
    return () => {
      window.cancelAnimationFrame(raf1);
      if (raf2) {
        window.cancelAnimationFrame(raf2);
      }
    };
  }, [isTransitioning]);

  const stepSlide = (delta: 1 | -1) => {
    if (trackIndex === 0 || trackIndex === slideCount + 1) {
      return;
    }
    const next = trackIndex + delta;
    if (next < 0 || next > slideCount + 1) {
      return;
    }
    setIsTransitioning(true);
    setTrackIndex(next);
  };

  const goToDot = (index: number) => {
    setIsTransitioning(true);
    setTrackIndex(index + 1);
  };

  useEffect(() => {
    if (isPaused || isDocumentHidden || !isTransitioning) {
      return;
    }
    const timer = window.setInterval(() => {
      setTrackIndex((current) => (current >= slideCount + 1 ? current : current + 1));
    }, AUTO_SLIDE_INTERVAL_MS);
    return () => window.clearInterval(timer);
  }, [isPaused, isDocumentHidden, isTransitioning, slideCount, activeSlide]);

  const handleTouchStart = (e: TouchEvent<HTMLElement>) => {
    touchStartXRef.current = e.touches[0]?.clientX ?? null;
  };

  const handleTouchEnd = (e: TouchEvent<HTMLElement>) => {
    const startX = touchStartXRef.current;
    touchStartXRef.current = null;
    if (startX === null) {
      return;
    }
    const endX = e.changedTouches[0]?.clientX;
    if (endX === undefined) {
      return;
    }
    const delta = endX - startX;
    if (Math.abs(delta) < SWIPE_THRESHOLD_PX) {
      return;
    }
    stepSlide(delta < 0 ? 1 : -1);
  };

  const renderCta = (cta: HeroCta, className: string, tabIndex: number) => {
    if (cta.to !== undefined) {
      return (
        <Link to={cta.to} tabIndex={tabIndex} className={className}>
          {cta.label}
        </Link>
      );
    }
    const { href } = cta;
    return (
      <a
        href={href}
        tabIndex={tabIndex}
        onClick={(e) => handleAnchorClick(e, href)}
        className={className}
      >
        {cta.label}
      </a>
    );
  };

  return (
    <div className="min-h-screen bg-[#FFFFFF] font-sans text-[#0F172A]">
      <header className="sticky top-0 z-30 border-b border-[#E2E8F0] bg-[#FFFFFF]">
        <div
          ref={headerBarRef}
          className="mx-auto flex max-w-6xl items-center justify-between gap-4 px-5 py-4 sm:px-8"
        >
          <Link to="/" className="text-lg font-bold tracking-tight text-[#0F172A]">
            ProcureVN
          </Link>

          <nav className="hidden items-center gap-8 md:flex" aria-label="Điều hướng chính">
            {NAV_ITEMS.map((item) => (
              <a
                key={item.href}
                href={item.href}
                onClick={(e) => handleAnchorClick(e, item.href)}
                className="text-sm font-medium text-[#64748B] transition-colors hover:text-[#0F172A]"
              >
                {item.label}
              </a>
            ))}
          </nav>

          <div className="hidden items-center gap-3 md:flex">
            <Link
              to="/login"
              className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-4 py-2 text-sm font-medium text-[#0F172A] transition-colors hover:bg-[#F8FAFC]"
            >
              Đăng nhập
            </Link>
            <Link
              to="/register"
              className="rounded-lg bg-[#2563EB] px-4 py-2 text-sm font-medium text-white transition-colors hover:bg-[#1D4ED8]"
            >
              Đăng ký
            </Link>
          </div>

          <button
            type="button"
            aria-label={menuOpen ? 'Đóng menu điều hướng' : 'Mở menu điều hướng'}
            aria-expanded={menuOpen}
            onClick={() => setMenuOpen((open) => !open)}
            className="inline-flex h-10 w-10 items-center justify-center rounded-lg border border-[#E2E8F0] text-[#0F172A] md:hidden"
          >
            {menuOpen ? (
              <X className="h-5 w-5" aria-hidden="true" />
            ) : (
              <Menu className="h-5 w-5" aria-hidden="true" />
            )}
          </button>
        </div>

        {menuOpen && (
          <div className="border-t border-[#E2E8F0] bg-[#FFFFFF] px-5 py-4 md:hidden">
            <nav className="flex flex-col gap-3" aria-label="Điều hướng di động">
              {NAV_ITEMS.map((item) => (
                <a
                  key={item.href}
                  href={item.href}
                  onClick={(e) => handleAnchorClick(e, item.href)}
                  className="py-1 text-sm font-medium text-[#0F172A]"
                >
                  {item.label}
                </a>
              ))}
            </nav>
            <div className="mt-4 flex flex-col gap-2 border-t border-[#E2E8F0] pt-4">
              <Link
                to="/login"
                onClick={() => setMenuOpen(false)}
                className="w-full rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-4 py-2.5 text-center text-sm font-medium text-[#0F172A]"
              >
                Đăng nhập
              </Link>
              <Link
                to="/register"
                onClick={() => setMenuOpen(false)}
                className="w-full rounded-lg bg-[#2563EB] px-4 py-2.5 text-center text-sm font-medium text-white"
              >
                Đăng ký
              </Link>
            </div>
          </div>
        )}
      </header>

      <main>
        <section
          aria-roledescription="carousel"
          aria-label="Điểm nổi bật ProcureVN"
          aria-live="off"
          onMouseEnter={() => setIsPaused(true)}
          onMouseLeave={() => setIsPaused(false)}
          onFocus={() => setIsPaused(true)}
          onBlur={(e) => {
            if (!e.currentTarget.contains(e.relatedTarget as Node | null)) {
              setIsPaused(false);
            }
          }}
          onTouchStart={handleTouchStart}
          onTouchEnd={handleTouchEnd}
          className="relative overflow-hidden bg-[#0F172A]"
        >
          <div
            className="flex will-change-transform"
            style={{
              transform: `translate3d(-${trackIndex * 100}%, 0, 0)`,
              transition: isTransitioning
                ? `transform ${SLIDE_TRANSITION_MS}ms cubic-bezier(0.22, 1, 0.36, 1)`
                : 'none',
            }}
            onTransitionEnd={(e) => {
              if (e.target === e.currentTarget && e.propertyName === 'transform') {
                snapIfClone();
              }
            }}
          >
            {EXTENDED_SLIDES.map((item) => {
              const { slide } = item;
              const isVisualActive = item.originalIndex === activeSlide;
              const tabIndex = !item.isClone && isVisualActive ? 0 : -1;
              return (
                <div
                  key={item.key}
                  aria-hidden={item.isClone || !isVisualActive}
                  className="relative flex min-h-[460px] w-full shrink-0 items-center overflow-hidden sm:min-h-[520px]"
                >
                  <img
                    src={slide.image}
                    alt={slide.alt}
                    loading={item.originalIndex === 0 ? 'eager' : 'lazy'}
                    className={`absolute inset-0 h-full w-full object-cover transition-transform duration-1000 ease-out ${
                      isVisualActive ? 'scale-100' : 'scale-105'
                    }`}
                  />
                  <div
                    aria-hidden="true"
                    className="absolute inset-0 bg-gradient-to-r from-[#0F172A]/90 via-[#0F172A]/70 to-[#0F172A]/30"
                  />
                  <div className="relative z-10 mx-auto w-full max-w-6xl px-12 py-16 sm:px-16 sm:py-20">
                    <div
                      className={`max-w-2xl transition-all duration-700 ease-out ${
                        isVisualActive ? 'translate-y-0 opacity-100' : 'translate-y-3 opacity-0'
                      }`}
                    >
                      <span className="inline-flex items-center rounded-full border border-white/25 bg-[#0F172A]/50 px-3 py-1 text-xs font-semibold uppercase tracking-wider text-white">
                        {slide.badge}
                      </span>
                      {!item.isClone && item.originalIndex === 0 ? (
                        <h1 className="mt-4 text-3xl font-bold leading-tight tracking-tight text-white sm:text-5xl">
                          {slide.title}
                        </h1>
                      ) : (
                        <h2 className="mt-4 text-3xl font-bold leading-tight tracking-tight text-white sm:text-5xl">
                          {slide.title}
                        </h2>
                      )}
                      <p className="mt-4 max-w-xl text-base leading-relaxed text-[#E2E8F0] sm:text-lg">
                        {slide.description}
                      </p>
                      <div className="mt-8 flex flex-wrap items-center gap-3">
                        {renderCta(
                          slide.primaryCta,
                          'rounded-lg bg-[#2563EB] px-5 py-2.5 text-sm font-medium text-white transition-colors hover:bg-[#1D4ED8] focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-white',
                          tabIndex,
                        )}
                        {renderCta(
                          slide.secondaryCta,
                          'rounded-lg border border-white/40 bg-white/10 px-5 py-2.5 text-sm font-medium text-white backdrop-blur-xs transition-colors hover:bg-white/20 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-white',
                          tabIndex,
                        )}
                      </div>
                    </div>
                  </div>
                </div>
              );
            })}
          </div>

          <button
            type="button"
            aria-label="Slide trước"
            onClick={() => stepSlide(-1)}
            className="absolute left-3 top-1/2 z-20 inline-flex h-9 w-9 -translate-y-1/2 items-center justify-center rounded-full border border-white/25 bg-[#0F172A]/60 text-white transition-colors hover:bg-[#0F172A]/90 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-white sm:left-5 sm:h-10 sm:w-10"
          >
            <ChevronLeft className="h-5 w-5" aria-hidden="true" />
          </button>

          <button
            type="button"
            aria-label="Slide tiếp theo"
            onClick={() => stepSlide(1)}
            className="absolute right-3 top-1/2 z-20 inline-flex h-9 w-9 -translate-y-1/2 items-center justify-center rounded-full border border-white/25 bg-[#0F172A]/60 text-white transition-colors hover:bg-[#0F172A]/90 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-white sm:right-5 sm:h-10 sm:w-10"
          >
            <ChevronRight className="h-5 w-5" aria-hidden="true" />
          </button>

          <div
            className="absolute bottom-5 left-1/2 z-20 flex -translate-x-1/2 items-center gap-2"
            role="group"
            aria-label="Chọn slide"
          >
            {HERO_SLIDES.map((slide, index) => {
              const isActive = index === activeSlide;
              return (
                <button
                  key={slide.image}
                  type="button"
                  aria-label={`Chuyển tới slide ${index + 1}`}
                  aria-current={isActive ? 'true' : undefined}
                  onClick={() => goToDot(index)}
                  className={`h-2.5 rounded-full transition-all focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-white ${
                    isActive ? 'w-8 bg-[#2563EB]' : 'w-2.5 bg-white/50 hover:bg-white/80'
                  }`}
                />
              );
            })}
          </div>

          <div
            aria-hidden="true"
            className="absolute inset-x-0 bottom-0 z-20 h-0.5 bg-white/15"
          >
            <div
              key={activeSlide}
              className="h-full origin-left bg-[#2563EB]"
              style={{
                animation: `hero-progress ${AUTO_SLIDE_INTERVAL_MS}ms linear forwards`,
                animationPlayState: isPaused || isDocumentHidden ? 'paused' : 'running',
              }}
            />
          </div>
        </section>

        <section className="mx-auto max-w-5xl px-5 py-12 sm:px-8 sm:py-16">
          <div className="grid grid-cols-1 gap-6 md:grid-cols-2">
            <div className="flex flex-col justify-between rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-7">
              <div>
                <div className="flex items-center justify-between">
                  <span className="text-xs font-semibold uppercase tracking-wider text-[#2563EB]">
                    Bên mua hàng
                  </span>
                  <Building2 className="h-5 w-5 text-[#2563EB]" aria-hidden="true" />
                </div>
                <h2 className="mt-4 text-xl font-semibold text-[#0F172A]">
                  Dành cho Doanh nghiệp Mua (Buyer)
                </h2>
                <p className="mt-2 text-sm leading-relaxed text-[#64748B]">
                  Tạo yêu cầu mua hàng và RFQ riêng tư, mời nhà cung cấp phù hợp, so sánh
                  báo giá trực quan, phê duyệt và phát hành PO.
                </p>
              </div>
              <div className="mt-7 flex flex-wrap items-center gap-4">
                <Link
                  to="/register?role=buyer"
                  className="rounded-lg bg-[#2563EB] px-4 py-2.5 text-sm font-medium text-white transition-colors hover:bg-[#1D4ED8]"
                >
                  Đăng ký Buyer
                </Link>
                <Link
                  to="/login?role=buyer"
                  className="text-sm font-medium text-[#2563EB] hover:underline"
                >
                  Đăng nhập Buyer
                </Link>
              </div>
            </div>

            <div className="flex flex-col justify-between rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-7">
              <div>
                <div className="flex items-center justify-between">
                  <span className="text-xs font-semibold uppercase tracking-wider text-[#64748B]">
                    Bên cung ứng
                  </span>
                  <Package className="h-5 w-5 text-[#0F172A]" aria-hidden="true" />
                </div>
                <h2 className="mt-4 text-xl font-semibold text-[#0F172A]">
                  Dành cho Nhà cung cấp (Supplier)
                </h2>
                <p className="mt-2 text-sm leading-relaxed text-[#64748B]">
                  Quản lý hồ sơ năng lực, xem các RFQ được mời, gửi báo giá bảo mật qua
                  biểu mẫu và theo dõi đơn đặt hàng (PO) nhận được.
                </p>
              </div>
              <div className="mt-7 flex flex-wrap items-center gap-4">
                <Link
                  to="/register?role=supplier"
                  className="rounded-lg bg-[#0F172A] px-4 py-2.5 text-sm font-medium text-white transition-colors hover:bg-[#0F172A]/90"
                >
                  Đăng ký Supplier
                </Link>
                <Link
                  to="/login?role=supplier"
                  className="text-sm font-medium text-[#0F172A] hover:underline"
                >
                  Đăng nhập Supplier
                </Link>
              </div>
            </div>
          </div>
        </section>

        <section
          id="quy-trinh"
          className="scroll-mt-20 border-y border-[#E2E8F0] bg-[#F8FAFC] py-16 sm:py-20"
        >
          <div className="mx-auto max-w-6xl px-5 sm:px-8">
            <h2 className="text-2xl font-bold tracking-tight text-[#0F172A] sm:text-3xl">
              Quy trình thu mua 4 bước
            </h2>
            <p className="mt-2 text-sm text-[#64748B] sm:text-base">
              Chuẩn hóa từ khâu lập yêu cầu đến khi phát hành đơn đặt hàng chính thức.
            </p>

            <div className="mt-10 grid grid-cols-1 gap-5 sm:grid-cols-2 lg:grid-cols-4">
              {WORKFLOW_STEPS.map((item) => (
                <div
                  key={item.step}
                  className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-6"
                >
                  <span className="text-xs font-semibold tabular-nums text-[#2563EB]">
                    {item.step}
                  </span>
                  <h3 className="mt-3 text-base font-semibold text-[#0F172A]">
                    {item.title}
                  </h3>
                  <p className="mt-2 text-sm leading-relaxed text-[#64748B]">
                    {item.description}
                  </p>
                </div>
              ))}
            </div>
          </div>
        </section>

        <section id="loi-ich" className="scroll-mt-20 bg-[#FFFFFF] py-16 sm:py-20">
          <div className="mx-auto max-w-6xl px-5 sm:px-8">
            <h2 className="text-2xl font-bold tracking-tight text-[#0F172A] sm:text-3xl">
              3 trụ cột lợi ích cốt lõi
            </h2>
            <p className="mt-2 text-sm text-[#64748B] sm:text-base">
              Thiết kế chuyên biệt cho tính tuân thủ, bảo mật báo giá và kiểm soát quyền truy cập.
            </p>

            <div className="mt-10 grid grid-cols-1 gap-6 md:grid-cols-3">
              {TRUST_PILLARS.map((pillar) => {
                const Icon = pillar.icon;
                return (
                  <div
                    key={pillar.title}
                    className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-6"
                  >
                    <div className="inline-flex h-10 w-10 items-center justify-center rounded-lg bg-[#EFF6FF] text-[#2563EB]">
                      <Icon className="h-5 w-5" aria-hidden="true" />
                    </div>
                    <h3 className="mt-4 text-base font-semibold text-[#0F172A]">
                      {pillar.title}
                    </h3>
                    <p className="mt-2 text-sm leading-relaxed text-[#64748B]">
                      {pillar.description}
                    </p>
                  </div>
                );
              })}
            </div>
          </div>
        </section>

        <section
          id="huong-dan"
          className="scroll-mt-20 border-t border-[#E2E8F0] bg-[#F8FAFC] py-16 sm:py-20"
        >
          <div className="mx-auto max-w-6xl px-5 sm:px-8">
            <h2 className="text-2xl font-bold tracking-tight text-[#0F172A] sm:text-3xl">
              Hướng dẫn bắt đầu nhanh
            </h2>
            <p className="mt-2 text-sm text-[#64748B] sm:text-base">
              Tài khoản chưa được xác minh sẽ không xem được RFQ riêng tư, báo giá hoặc tài liệu nội bộ.
            </p>

            <div className="mt-8 grid grid-cols-1 gap-5 md:grid-cols-3">
              {QUICK_GUIDE.map((item) => (
                <div
                  key={item.step}
                  className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-6"
                >
                  <span className="inline-flex h-7 w-7 items-center justify-center rounded-full border border-[#E2E8F0] bg-[#F8FAFC] text-xs font-semibold tabular-nums text-[#0F172A]">
                    {item.step}
                  </span>
                  <h3 className="mt-3 text-base font-semibold text-[#0F172A]">
                    {item.title}
                  </h3>
                  <p className="mt-2 text-sm leading-relaxed text-[#64748B]">
                    {item.description}
                  </p>
                </div>
              ))}
            </div>
          </div>
        </section>
      </main>

      <footer id="ho-tro" className="scroll-mt-20 border-t border-[#E2E8F0] bg-[#FFFFFF]">
        <div className="mx-auto flex max-w-6xl flex-col gap-6 px-5 py-10 sm:px-8 md:flex-row md:items-center md:justify-between">
          <div>
            <p className="text-base font-bold text-[#0F172A]">ProcureVN</p>
            <p className="mt-1 text-xs text-[#64748B]">
              © 2026 ProcureVN. Prototype nền tảng thu mua B2B minh bạch &amp; bảo mật.
            </p>
            <p className="mt-2 text-xs text-[#64748B]">
              Email hỗ trợ:{' '}
              <span className="font-medium text-[#0F172A]">support@procurevn.demo</span>
              {' · '}
              Hotline mẫu: <span className="font-medium text-[#0F172A]">1900 1234</span>
            </p>
          </div>

          <div className="flex flex-wrap gap-6 text-xs font-medium text-[#64748B]">
            <a
              href="#quy-trinh"
              onClick={(e) => handleAnchorClick(e, '#quy-trinh')}
              className="hover:text-[#0F172A]"
            >
              Quy trình thu mua
            </a>
            <a
              href="#loi-ich"
              onClick={(e) => handleAnchorClick(e, '#loi-ich')}
              className="hover:text-[#0F172A]"
            >
              Lợi ích &amp; bảo mật
            </a>
            <a
              href="#huong-dan"
              onClick={(e) => handleAnchorClick(e, '#huong-dan')}
              className="hover:text-[#0F172A]"
            >
              Hướng dẫn sử dụng
            </a>
            <Link to="/login" className="hover:text-[#0F172A]">
              Đăng nhập
            </Link>
          </div>
        </div>
      </footer>
    </div>
  );
}

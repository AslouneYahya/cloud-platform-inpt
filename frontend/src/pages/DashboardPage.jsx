import React, { useState, useEffect } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { beginOAuthLink, getMe, getOAuthStatus, logout } from '../api/auth.js';
import VmManager from '../components/VmManager.jsx';

/* ─── Design tokens ─────────────────────────────────────────────────────── */
const INPT_BLUE    = '#003366';
const INPT_BLUE_LT = '#004a99';
const BG_PAGE      = '#f0f4f8';
const BG_CARD      = '#ffffff';
const STATUS_COLORS = {
  active:   { bg: '#e6f4ea', color: '#1e7e34', dot: '#28a745' },
  inactive: { bg: '#fdecea', color: '#c0392b', dot: '#dc3545' },
  pending:  { bg: '#fff3cd', color: '#856404', dot: '#ffc107' },
  default:  { bg: '#e9ecef', color: '#495057', dot: '#6c757d' },
};

/* ─── Styles ─────────────────────────────────────────────────────────────── */
const styles = {
  page: {
    minHeight: '100vh',
    background: BG_PAGE,
    fontFamily: "'Segoe UI', system-ui, -apple-system, sans-serif",
  },
  navbar: {
    background: INPT_BLUE,
    color: '#fff',
    display: 'flex',
    alignItems: 'center',
    justifyContent: 'space-between',
    padding: '0 2rem',
    height: '60px',
    boxShadow: '0 2px 8px rgba(0,0,0,0.18)',
  },
  navBrand: {
    display: 'flex',
    alignItems: 'center',
    gap: '0.65rem',
    fontWeight: '700',
    fontSize: '1.05rem',
    letterSpacing: '-0.3px',
  },
  navBrandIcon: {
    width: '34px',
    height: '34px',
    borderRadius: '8px',
    background: 'rgba(255,255,255,0.18)',
    display: 'flex',
    alignItems: 'center',
    justifyContent: 'center',
    fontWeight: '800',
    fontSize: '0.85rem',
  },
  navRight: {
    display: 'flex',
    alignItems: 'center',
    gap: '0.75rem',
  },
  navEmail: {
    fontSize: '0.85rem',
    color: 'rgba(255,255,255,0.80)',
  },
  logoutBtn: {
    background: 'rgba(255,255,255,0.15)',
    color: '#fff',
    border: '1.5px solid rgba(255,255,255,0.35)',
    borderRadius: '6px',
    padding: '0.35rem 0.85rem',
    fontWeight: '600',
    fontSize: '0.85rem',
    cursor: 'pointer',
    transition: 'background 0.15s',
  },
  main: {
    maxWidth: '860px',
    margin: '0 auto',
    padding: '2.5rem 1.25rem',
  },
  welcomeCard: {
    background: BG_CARD,
    borderRadius: '12px',
    boxShadow: '0 2px 16px rgba(0,0,0,0.08)',
    padding: '2rem 2.25rem',
    marginBottom: '1.5rem',
  },
  welcomeHeading: {
    color: INPT_BLUE,
    fontWeight: '700',
    fontSize: '1.5rem',
    margin: '0 0 0.25rem 0',
  },
  welcomeSub: {
    color: '#4a5568',
    fontSize: '0.9rem',
    margin: 0,
  },
  bannerSuccess: {
    background: '#e6f4ea',
    border: '1px solid #1e7e34',
    color: '#1e7e34',
    borderRadius: '8px',
    padding: '0.75rem 1rem',
    fontSize: '0.9rem',
    marginBottom: '1.25rem',
    fontWeight: '500',
  },
  bannerError: {
    background: '#fdecea',
    border: '1px solid #c0392b',
    color: '#9b2c2c',
    borderRadius: '8px',
    padding: '0.75rem 1rem',
    fontSize: '0.9rem',
    marginBottom: '1.25rem',
    fontWeight: '500',
  },
  infoCard: {
    background: BG_CARD,
    borderRadius: '12px',
    boxShadow: '0 2px 16px rgba(0,0,0,0.08)',
    padding: '1.5rem 2.25rem',
    marginBottom: '1.5rem',
  },
  infoCardTitle: {
    color: INPT_BLUE,
    fontWeight: '700',
    fontSize: '1rem',
    marginTop: 0,
    marginBottom: '1rem',
    paddingBottom: '0.65rem',
    borderBottom: '1.5px solid #e2e8f0',
  },
  infoRow: {
    display: 'flex',
    alignItems: 'center',
    justifyContent: 'space-between',
    padding: '0.55rem 0',
    borderBottom: '1px solid #f0f4f8',
    gap: '1rem',
  },
  infoLabel: {
    color: '#4a5568',
    fontSize: '0.875rem',
    fontWeight: '500',
  },
  infoValue: {
    color: '#2d3748',
    fontSize: '0.875rem',
    fontWeight: '600',
    textAlign: 'right',
    maxWidth: '60%',
    wordBreak: 'break-all',
  },
  linkBtn: {
    background: INPT_BLUE,
    color: '#fff',
    border: 'none',
    borderRadius: '6px',
    padding: '0.4rem 0.9rem',
    minHeight: '36px',
    fontSize: '0.84rem',
    fontWeight: '600',
    cursor: 'pointer',
    transition: 'background 0.15s',
  },
  linkBtnDisabled: {
    background: '#90a4c0',
    cursor: 'not-allowed',
  },
  statusBadge: {
    display: 'inline-flex',
    alignItems: 'center',
    gap: '0.4rem',
    borderRadius: '999px',
    padding: '0.2rem 0.7rem',
    fontSize: '0.8rem',
    fontWeight: '600',
  },
  statusDot: {
    width: '8px',
    height: '8px',
    borderRadius: '50%',
    flexShrink: 0,
  },
  loadingWrapper: {
    display: 'flex',
    flexDirection: 'column',
    alignItems: 'center',
    justifyContent: 'center',
    minHeight: '60vh',
    gap: '1rem',
  },
  spinner: {
    width: '40px',
    height: '40px',
    border: `4px solid #e2e8f0`,
    borderTopColor: INPT_BLUE,
    borderRadius: '50%',
    animation: 'spin 0.75s linear infinite',
  },
  spinnerLabel: {
    color: '#4a5568',
    fontSize: '0.9rem',
  },
};

/* ─── Inject spinner & focus styles once ─────────────────────────────────── */
if (typeof document !== 'undefined' && !document.getElementById('dash-spin-style')) {
  const styleEl = document.createElement('style');
  styleEl.id = 'dash-spin-style';
  styleEl.textContent = `
    @keyframes spin { to { transform: rotate(360deg); } }
    .inpt-dash-focus:focus-visible { outline: 3px solid ${INPT_BLUE_LT}; outline-offset: 2px; }
  `;
  document.head.appendChild(styleEl);
}

/* ─── Status badge helper ────────────────────────────────────────────────── */
function StatusBadge({ status }) {
  const s = status ? status.toLowerCase() : 'default';
  const theme = STATUS_COLORS[s] || STATUS_COLORS.default;
  return (
    <span style={{ ...styles.statusBadge, background: theme.bg, color: theme.color }}>
      <span style={{ ...styles.statusDot, background: theme.dot }} />
      {status ? status.charAt(0).toUpperCase() + status.slice(1) : 'Unknown'}
    </span>
  );
}

const OAUTH_PROVIDERS = [
  { id: 'google', label: 'Google' },
  { id: 'github', label: 'GitHub' },
];

/* ─── Component ──────────────────────────────────────────────────────────── */
export default function DashboardPage() {
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();

  const [user,          setUser]          = useState(null);
  const [oauthStatus,   setOauthStatus]   = useState(null);
  const [oauthBanner,   setOauthBanner]   = useState(null);
  const [linkingId,     setLinkingId]     = useState('');
  const [pageLoading,   setPageLoading]   = useState(true);
  const [logoutLoading, setLogoutLoading] = useState(false);
  const [btnHovered,    setBtnHovered]    = useState(false);

  useEffect(() => {
    const oauthResult = searchParams.get('oauth');
    if (!oauthResult) return;

    if (oauthResult === 'success') {
      setOauthBanner({
        type: 'success',
        text: 'Signed in successfully with your external provider.',
      });
    } else if (oauthResult === 'linked') {
      setOauthBanner({
        type: 'success',
        text: 'External sign-in provider linked to your INPT Cloud account.',
      });
    } else if (oauthResult === 'link-failed') {
      setOauthBanner({
        type: 'error',
        text: 'Could not link that external provider. Verify that the account email is confirmed and not already linked elsewhere.',
      });
    }
    navigate('/dashboard', { replace: true });
  }, [searchParams, navigate]);

  /* On mount: verify session by fetching the current user profile */
  useEffect(() => {
    let cancelled = false;
    (async () => {
      try {
        const res = await getMe();
        if (!cancelled) {
          const payload = res.data?.data || res.data;
          setUser(payload);
        }
        try {
          const statusRes = await getOAuthStatus();
          if (!cancelled && statusRes.data?.data) {
            setOauthStatus(statusRes.data.data);
          }
        } catch {
          // Non-fatal: dashboard continues even if provider metadata is absent
        }
      } catch (err) {
        if (cancelled) return;
        navigate('/login', { replace: true });
      } finally {
        if (!cancelled) setPageLoading(false);
      }
    })();
    return () => { cancelled = true; };
  }, [navigate]);

  async function handleLogout() {
    setLogoutLoading(true);
    try {
      await logout();
    } catch {
      // Clear local state and redirect even if server logout fails
    } finally {
      navigate('/login', { replace: true });
    }
  }

  async function handleLinkProvider(providerId, label) {
    setOauthBanner(null);
    setLinkingId(providerId);
    try {
      const res = await beginOAuthLink(providerId);
      const authorizationUrl = res.data?.data?.authorizationUrl;
      if (authorizationUrl) {
        window.location.assign(authorizationUrl);
        return;
      }
      setOauthBanner({
        type: 'error',
        text: `Unable to start ${label} account linking.`,
      });
    } catch (err) {
      const msg = err?.response?.data?.message || `Unable to link ${label} right now.`;
      setOauthBanner({ type: 'error', text: msg });
    } finally {
      setLinkingId('');
    }
  }

  /* ── Loading state ─────────────────────────────────────────────────────── */
  if (pageLoading) {
    return (
      <div style={styles.page}>
        <div style={styles.loadingWrapper}>
          <div style={styles.spinner} aria-hidden="true" />
          <span style={styles.spinnerLabel}>Loading your workspace…</span>
        </div>
      </div>
    );
  }

  /* ── Authenticated view ───────────────────────────────────────────────── */
  const displayName = user?.name || user?.email || 'User';
  const email       = user?.email || '—';
  const role        = user?.role  || '—';
  const status      = user?.status || user?.accountStatus || 'active';
  const createdAt   = user?.createdAt
    ? new Date(user.createdAt).toLocaleDateString('en-GB', {
        day: 'numeric', month: 'long', year: 'numeric',
      })
    : '—';
  const linkedProviders = Array.isArray(oauthStatus?.linkedProviders)
    ? oauthStatus.linkedProviders
    : [];
  const configuredProviders = oauthStatus?.providers || {};

  return (
    <div style={styles.page}>
      {/* Navbar */}
      <nav style={styles.navbar} aria-label="Main navigation">
        <div style={styles.navBrand}>
          <div style={styles.navBrandIcon}>CP</div>
          Cloud Platform — INPT
        </div>
        <div style={styles.navRight}>
          <span style={styles.navEmail}>{email}</span>
          <button
            className="inpt-dash-focus"
            onClick={handleLogout}
            disabled={logoutLoading}
            onMouseEnter={() => setBtnHovered(true)}
            onMouseLeave={() => setBtnHovered(false)}
            style={{
              ...styles.logoutBtn,
              ...(btnHovered && !logoutLoading
                ? { background: 'rgba(255,255,255,0.28)' }
                : {}),
              ...(logoutLoading ? { opacity: 0.65, cursor: 'not-allowed' } : {}),
            }}
          >
            {logoutLoading ? 'Signing out…' : 'Sign out'}
          </button>
        </div>
      </nav>

      {/* Main content */}
      <main style={styles.main}>
        {oauthBanner && (
          <div
            style={oauthBanner.type === 'success' ? styles.bannerSuccess : styles.bannerError}
            role={oauthBanner.type === 'success' ? 'status' : 'alert'}
          >
            {oauthBanner.text}
          </div>
        )}

        {/* Welcome card */}
        <div style={styles.welcomeCard}>
          <h1 style={styles.welcomeHeading}>Welcome, {displayName} 👋</h1>
          <p style={styles.welcomeSub}>
            You are successfully authenticated to the INPT Cloud Platform.
          </p>
        </div>

        {/* Account info card */}
        <div style={styles.infoCard}>
          <h2 style={styles.infoCardTitle}>Account Details</h2>

          <div style={styles.infoRow}>
            <span style={styles.infoLabel}>Email address</span>
            <span style={styles.infoValue}>{email}</span>
          </div>

          {user?.name && (
            <div style={styles.infoRow}>
              <span style={styles.infoLabel}>Full name</span>
              <span style={styles.infoValue}>{user.name}</span>
            </div>
          )}

          <div style={styles.infoRow}>
            <span style={styles.infoLabel}>Role</span>
            <span style={styles.infoValue}>{role}</span>
          </div>

          <div style={styles.infoRow}>
            <span style={styles.infoLabel}>Account status</span>
            <span style={styles.infoValue}>
              <StatusBadge status={status} />
            </span>
          </div>

          {createdAt !== '—' && (
            <div style={{ ...styles.infoRow, borderBottom: 'none' }}>
              <span style={styles.infoLabel}>Member since</span>
              <span style={styles.infoValue}>{createdAt}</span>
            </div>
          )}
        </div>

        {/* Connected external OAuth 2.0 providers */}
        <div style={styles.infoCard}>
          <h2 style={styles.infoCardTitle}>Connected Sign-In Providers</h2>

          {OAUTH_PROVIDERS.map(({ id, label }, idx) => {
            const isLinked     = linkedProviders.includes(id);
            const isConfigured = Boolean(configuredProviders[id]);
            const isLast       = idx === OAUTH_PROVIDERS.length - 1;
            const isLinking    = linkingId === id;

            return (
              <div
                key={id}
                style={{
                  ...styles.infoRow,
                  ...(isLast ? { borderBottom: 'none' } : {}),
                }}
              >
                <span style={styles.infoLabel}>{label}</span>
                <span>
                  {isLinked ? (
                    <StatusBadge status="Linked" />
                  ) : isConfigured ? (
                    <button
                      type="button"
                      className="inpt-dash-focus"
                      disabled={Boolean(linkingId)}
                      onClick={() => handleLinkProvider(id, label)}
                      style={{
                        ...styles.linkBtn,
                        ...(linkingId ? styles.linkBtnDisabled : {}),
                      }}
                    >
                      {isLinking ? 'Redirecting…' : `Link ${label}`}
                    </button>
                  ) : (
                    <span style={{ ...styles.statusBadge, background: '#e9ecef', color: '#495057' }}>
                      Not configured
                    </span>
                  )}
                </span>
              </div>
            );
          })}
        </div>

        {/* US2: Virtual Machine Lifecycle & Monitoring Module */}
        <VmManager />
      </main>
    </div>
  );
}

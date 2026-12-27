import React, { useEffect, useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { getOAuthStatus, login } from '../api/auth.js';

/* ─── Design tokens ─────────────────────────────────────────────────────── */
const INPT_BLUE     = '#003366';
const INPT_BLUE_LT  = '#004a99';
const ERROR_RED     = '#c0392b';
const INFO_BLUE_BG  = '#ebf4ff';
const INFO_BLUE_BD  = '#2b6cb0';
const INFO_BLUE_TXT = '#1a365d';
const BORDER_COLOR  = '#cbd5e0';
const BG_PAGE       = '#f0f4f8';
const BG_CARD       = '#ffffff';

/* ─── Inline style objects ───────────────────────────────────────────────── */
const styles = {
  page: {
    minHeight: '100vh',
    background: BG_PAGE,
    display: 'flex',
    flexDirection: 'column',
    alignItems: 'center',
    justifyContent: 'center',
    fontFamily: "'Segoe UI', system-ui, -apple-system, sans-serif",
    padding: '1rem',
    boxSizing: 'border-box',
  },
  card: {
    background: BG_CARD,
    borderRadius: '12px',
    boxShadow: '0 4px 24px rgba(0,0,0,0.10)',
    padding: '2.5rem 2.25rem',
    width: '100%',
    maxWidth: '420px',
    boxSizing: 'border-box',
  },
  logo: {
    display: 'flex',
    alignItems: 'center',
    justifyContent: 'center',
    marginBottom: '1.75rem',
    gap: '0.75rem',
  },
  logoIcon: {
    width: '44px',
    height: '44px',
    borderRadius: '10px',
    background: INPT_BLUE,
    display: 'flex',
    alignItems: 'center',
    justifyContent: 'center',
    color: '#fff',
    fontWeight: '700',
    fontSize: '1.15rem',
    letterSpacing: '-0.5px',
    flexShrink: 0,
  },
  logoText: {
    display: 'flex',
    flexDirection: 'column',
    lineHeight: 1.2,
  },
  logoTitle: {
    color: INPT_BLUE,
    fontWeight: '700',
    fontSize: '1.1rem',
  },
  logoSubtitle: {
    color: '#4a5568',
    fontSize: '0.78rem',
  },
  heading: {
    color: INPT_BLUE,
    fontWeight: '700',
    fontSize: '1.45rem',
    textAlign: 'center',
    marginBottom: '0.25rem',
    marginTop: 0,
  },
  subheading: {
    color: '#4a5568',
    fontSize: '0.875rem',
    textAlign: 'center',
    marginBottom: '1.75rem',
    marginTop: 0,
  },
  formGroup: {
    marginBottom: '1rem',
  },
  label: {
    display: 'block',
    color: '#2d3748',
    fontWeight: '600',
    fontSize: '0.85rem',
    marginBottom: '0.35rem',
  },
  input: {
    width: '100%',
    padding: '0.65rem 0.85rem',
    border: `1.5px solid ${BORDER_COLOR}`,
    borderRadius: '7px',
    fontSize: '0.95rem',
    color: '#1a202c',
    background: '#f7fafc',
    outline: 'none',
    boxSizing: 'border-box',
    transition: 'border-color 0.15s',
  },
  inputFocus: {
    borderColor: INPT_BLUE,
    background: '#fff',
  },
  inputError: {
    borderColor: ERROR_RED,
  },
  fieldHint: {
    fontSize: '0.75rem',
    color: '#4a5568',
    marginTop: '0.25rem',
  },
  errorBox: {
    background: '#fdecea',
    border: `1px solid ${ERROR_RED}`,
    color: '#9b2c2c',
    borderRadius: '7px',
    padding: '0.65rem 0.9rem',
    fontSize: '0.875rem',
    marginBottom: '1rem',
    display: 'flex',
    alignItems: 'flex-start',
    gap: '0.5rem',
    lineHeight: 1.4,
  },
  infoBox: {
    background: INFO_BLUE_BG,
    border: `1px solid ${INFO_BLUE_BD}`,
    color: INFO_BLUE_TXT,
    borderRadius: '7px',
    padding: '0.65rem 0.9rem',
    fontSize: '0.875rem',
    marginBottom: '1rem',
    display: 'flex',
    alignItems: 'flex-start',
    gap: '0.5rem',
    lineHeight: 1.4,
  },
  submitBtn: {
    width: '100%',
    minHeight: '44px',
    padding: '0.75rem',
    background: INPT_BLUE,
    color: '#fff',
    border: 'none',
    borderRadius: '7px',
    fontWeight: '700',
    fontSize: '1rem',
    cursor: 'pointer',
    marginTop: '0.5rem',
    display: 'flex',
    alignItems: 'center',
    justifyContent: 'center',
    gap: '0.6rem',
    transition: 'background 0.15s',
  },
  submitBtnHover: {
    background: INPT_BLUE_LT,
  },
  submitBtnDisabled: {
    background: '#90a4c0',
    cursor: 'not-allowed',
  },
  divider: {
    display: 'flex',
    alignItems: 'center',
    gap: '0.75rem',
    margin: '1.35rem 0 1rem',
    color: '#4a5568',
    fontSize: '0.8rem',
    fontWeight: '600',
  },
  dividerLine: {
    flex: 1,
    height: '1px',
    background: '#e2e8f0',
  },
  providerStack: {
    display: 'flex',
    flexDirection: 'column',
    gap: '0.65rem',
  },
  providerBtn: {
    width: '100%',
    minHeight: '44px',
    padding: '0.65rem 1rem',
    background: '#ffffff',
    color: '#1a202c',
    border: `1.5px solid ${BORDER_COLOR}`,
    borderRadius: '7px',
    fontWeight: '600',
    fontSize: '0.94rem',
    cursor: 'pointer',
    display: 'flex',
    alignItems: 'center',
    justifyContent: 'center',
    gap: '0.65rem',
    transition: 'background 0.15s, border-color 0.15s',
    boxSizing: 'border-box',
  },
  providerBtnHover: {
    background: '#f7fafc',
    borderColor: '#a0aec0',
  },
  providerBtnDisabled: {
    background: '#f7fafc',
    color: '#4a5568',
    cursor: 'not-allowed',
  },
  spinner: {
    width: '18px',
    height: '18px',
    border: '2.5px solid rgba(255,255,255,0.4)',
    borderTopColor: '#fff',
    borderRadius: '50%',
    animation: 'spin 0.7s linear infinite',
    display: 'inline-block',
    flexShrink: 0,
  },
  footer: {
    textAlign: 'center',
    color: '#4a5568',
    fontSize: '0.78rem',
    marginTop: '2rem',
  },
};

/* ─── Keyframes, focus indicator & mobile responsive CSS injected once ─────── */
if (typeof document !== 'undefined' && !document.getElementById('login-spin-style')) {
  const styleEl = document.createElement('style');
  styleEl.id = 'login-spin-style';
  styleEl.textContent = `
    @keyframes spin { to { transform: rotate(360deg); } }
    .inpt-focusable:focus-visible { outline: 3px solid ${INPT_BLUE_LT}; outline-offset: 2px; }
    @media (max-width: 480px) {
      .inpt-auth-card { padding: 1.75rem 1.25rem !important; }
    }
  `;
  document.head.appendChild(styleEl);
}

/* ─── Validation helpers ─────────────────────────────────────────────────── */
const EMAIL_RE = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

function validateEmail(val) {
  return EMAIL_RE.test(val);
}

function validatePassword(val) {
  return val.length >= 8;
}

/* ─── Provider icons (decorative, hidden from screen readers) ────────────── */
function GoogleIcon() {
  return (
    <svg width="18" height="18" viewBox="0 0 24 24" aria-hidden="true" focusable="false">
      <path
        fill="#4285F4"
        d="M23.745 12.27c0-.7-.06-1.4-.19-2.07H12v4.51h6.6c-.29 1.52-1.14 2.82-2.4 3.68v3.05h3.88c2.27-2.09 3.665-5.17 3.665-9.17Z"
      />
      <path
        fill="#34A853"
        d="M12 24c3.24 0 5.95-1.08 7.93-2.91l-3.88-3.05c-1.08.72-2.45 1.16-4.05 1.16-3.12 0-5.77-2.11-6.72-4.96H1.29v3.14C3.26 21.3 7.31 24 12 24Z"
      />
      <path
        fill="#FBBC05"
        d="M5.28 14.24c-.24-.72-.38-1.49-.38-2.24s.14-1.52.38-2.24V6.62H1.29C.47 8.24 0 10.06 0 12s.47 3.76 1.29 5.38l3.99-3.14Z"
      />
      <path
        fill="#EA4335"
        d="M12 4.75c1.77 0 3.35.61 4.6 1.8l3.42-3.42C17.95 1.19 15.24 0 12 0 7.31 0 3.26 2.7 1.29 6.62l3.99 3.14c.95-2.85 3.6-4.96 6.72-4.96Z"
      />
    </svg>
  );
}

function GitHubIcon() {
  return (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true" focusable="false">
      <path
        fillRule="evenodd"
        clipRule="evenodd"
        d="M12 0C5.37 0 0 5.37 0 12c0 5.31 3.435 9.795 8.205 11.385.6.105.825-.255.825-.57 0-.285-.015-1.23-.015-2.235-3.015.555-3.795-.735-4.035-1.41-.135-.345-.72-1.41-1.23-1.695-.42-.225-1.02-.78-.015-.795.945-.015 1.62.87 1.845 1.23 1.08 1.815 2.805 1.305 3.495.99.105-.78.42-1.305.765-1.605-2.67-.3-5.46-1.335-5.46-5.925 0-1.305.465-2.385 1.23-3.225-.12-.3-.54-1.53.12-3.18 0 0 1.005-.315 3.3 1.23.96-.27 1.98-.405 3-.405s2.04.135 3 .405c2.295-1.56 3.3-1.23 3.3-1.23.66 1.65.24 2.88.12 3.18.765.84 1.23 1.905 1.23 3.225 0 4.605-2.805 5.625-5.475 5.925.435.375.81 1.095.81 2.22 0 1.605-.015 2.895-.015 3.3 0 .315.225.69.825.57A12.02 12.02 0 0 0 24 12c0-6.63-5.37-12-12-12Z"
      />
    </svg>
  );
}

/* ─── Component ──────────────────────────────────────────────────────────── */
export default function LoginPage() {
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();

  const [email,    setEmail]    = useState('');
  const [password, setPassword] = useState('');
  const [error,    setError]    = useState('');
  const [oauthNotice, setOauthNotice] = useState(null);
  const [providers, setProviders] = useState(null);
  const [loading,  setLoading]  = useState(false);

  // Hover / focus state for styling
  const [emailFocused,    setEmailFocused]    = useState(false);
  const [passwordFocused, setPasswordFocused] = useState(false);
  const [btnHovered,      setBtnHovered]      = useState(false);
  const [hoveredProvider, setHoveredProvider] = useState('');

  // Handle OAuth callback query status once and keep URL clean for retries
  useEffect(() => {
    const oauthResult = searchParams.get('oauth');
    if (!oauthResult) return;

    if (oauthResult === 'link-required') {
      setOauthNotice({
        type: 'info',
        text: 'An account with that email already exists. Sign in with your email and password first, then link this provider from your dashboard.',
      });
    } else if (oauthResult === 'unavailable') {
      setOauthNotice({
        type: 'error',
        text: 'External sign-in is not configured in this environment. You can still sign in with your email and password.',
      });
    } else if (oauthResult !== 'success' && oauthResult !== 'linked') {
      setOauthNotice({
        type: 'error',
        text: 'External sign-in could not be completed. Please try again or sign in with your email and password.',
      });
    }
    navigate('/login', { replace: true });
  }, [searchParams, navigate]);

  // Discover configured providers without blocking email/password login
  useEffect(() => {
    let cancelled = false;
    (async () => {
      try {
        const res = await getOAuthStatus();
        const providerMap = res.data?.data?.providers;
        if (!cancelled && providerMap && typeof providerMap === 'object') {
          setProviders(providerMap);
        }
      } catch {
        // Provider status lookup is optional; local sign-in remains unaffected
      }
    })();
    return () => { cancelled = true; };
  }, []);

  // Client-side format hints (non-blocking — shown only as hints)
  const emailInvalid  = email.length > 0    && !validateEmail(email);
  const passwordShort = password.length > 0 && !validatePassword(password);

  async function handleSubmit(e) {
    e.preventDefault();
    setError('');
    setOauthNotice(null);

    // Basic client-side gate: prevent submission if obviously wrong format
    if (!validateEmail(email) || !validatePassword(password)) {
      // Soft UX: just show a neutral message, don't reveal which field failed
      setError('Please enter a valid email and a password of at least 8 characters.');
      return;
    }

    setLoading(true);
    try {
      await login(email, password);
      navigate('/dashboard', { replace: true });
    } catch (err) {
      // Anti-enumeration: never disclose whether the email exists or not.
      // Use a single generic message regardless of the server's actual error.
      const serverMsg = err?.response?.data?.message;
      if (serverMsg && typeof serverMsg === 'string' && serverMsg.length < 120) {
        const lower = serverMsg.toLowerCase();
        const isSafe =
          !lower.includes('email') &&
          !lower.includes('not found') &&
          !lower.includes('user') &&
          !lower.includes('account') &&
          !lower.includes('exist');
        setError(isSafe ? serverMsg : 'Invalid credentials. Please try again.');
      } else {
        setError('Invalid credentials. Please try again.');
      }
    } finally {
      setLoading(false);
    }
  }

  function handleOAuthSignIn(providerId, label) {
    setError('');
    setOauthNotice(null);

    if (providers && providers[providerId] === false) {
      setOauthNotice({
        type: 'error',
        text: `${label} sign-in is not configured in this environment. Please sign in with your email and password.`,
      });
      return;
    }

    window.location.assign(`/api/auth/oauth2/authorization/${providerId}`);
  }

  const isDisabled = loading;

  return (
    <div style={styles.page}>
      <div className="inpt-auth-card" style={styles.card}>

        {/* Logo / Branding */}
        <div style={styles.logo}>
          <div style={styles.logoIcon}>CP</div>
          <div style={styles.logoText}>
            <span style={styles.logoTitle}>Cloud Platform</span>
            <span style={styles.logoSubtitle}>Institut National des Postes et Télécommunications</span>
          </div>
        </div>

        <h1 style={styles.heading}>Sign in</h1>
        <p style={styles.subheading}>Enter your INPT credentials to continue</p>

        {/* OAuth status / recovery alert */}
        {oauthNotice && (
          <div
            style={oauthNotice.type === 'info' ? styles.infoBox : styles.errorBox}
            role={oauthNotice.type === 'info' ? 'status' : 'alert'}
          >
            <span aria-hidden="true">{oauthNotice.type === 'info' ? 'ℹ' : '⚠'}</span>
            <span>{oauthNotice.text}</span>
          </div>
        )}

        {/* Password form error alert */}
        {error && (
          <div style={styles.errorBox} role="alert">
            <span aria-hidden="true">⚠</span>
            <span>{error}</span>
          </div>
        )}

        <form onSubmit={handleSubmit} noValidate>
          {/* Email field */}
          <div style={styles.formGroup}>
            <label htmlFor="email" style={styles.label}>Email address</label>
            <input
              id="email"
              className="inpt-focusable"
              type="email"
              autoComplete="email"
              value={email}
              onChange={e => setEmail(e.target.value)}
              onFocus={() => setEmailFocused(true)}
              onBlur={() => setEmailFocused(false)}
              placeholder="you@inpt.ac.ma"
              disabled={loading}
              required
              aria-invalid={emailInvalid}
              style={{
                ...styles.input,
                ...(emailFocused  ? styles.inputFocus : {}),
                ...(emailInvalid  ? styles.inputError : {}),
              }}
            />
            {emailInvalid && (
              <p style={{ ...styles.fieldHint, color: ERROR_RED }}>
                Please enter a valid email address.
              </p>
            )}
          </div>

          {/* Password field */}
          <div style={styles.formGroup}>
            <label htmlFor="password" style={styles.label}>Password</label>
            <input
              id="password"
              className="inpt-focusable"
              type="password"
              autoComplete="current-password"
              value={password}
              onChange={e => setPassword(e.target.value)}
              onFocus={() => setPasswordFocused(true)}
              onBlur={() => setPasswordFocused(false)}
              placeholder="••••••••"
              disabled={loading}
              required
              aria-invalid={passwordShort}
              style={{
                ...styles.input,
                ...(passwordFocused ? styles.inputFocus : {}),
                ...(passwordShort   ? styles.inputError : {}),
              }}
            />
            {passwordShort && (
              <p style={{ ...styles.fieldHint, color: ERROR_RED }}>
                Password must be at least 8 characters.
              </p>
            )}
          </div>

          {/* Submit button */}
          <button
            type="submit"
            className="inpt-focusable"
            disabled={isDisabled}
            onMouseEnter={() => setBtnHovered(true)}
            onMouseLeave={() => setBtnHovered(false)}
            style={{
              ...styles.submitBtn,
              ...(isDisabled  ? styles.submitBtnDisabled : {}),
              ...(!isDisabled && btnHovered ? styles.submitBtnHover : {}),
            }}
          >
            {loading && <span style={styles.spinner} aria-hidden="true" />}
            {loading ? 'Signing in…' : 'Sign in'}
          </button>
        </form>

        {/* Federated OAuth 2.0 providers */}
        <div style={styles.divider} role="separator" aria-label="or continue with">
          <span style={styles.dividerLine} />
          <span>or continue with</span>
          <span style={styles.dividerLine} />
        </div>

        <div style={styles.providerStack}>
          <button
            type="button"
            className="inpt-focusable"
            disabled={isDisabled}
            onClick={() => handleOAuthSignIn('google', 'Google')}
            onMouseEnter={() => setHoveredProvider('google')}
            onMouseLeave={() => setHoveredProvider('')}
            style={{
              ...styles.providerBtn,
              ...(isDisabled ? styles.providerBtnDisabled : {}),
              ...(!isDisabled && hoveredProvider === 'google' ? styles.providerBtnHover : {}),
            }}
          >
            <GoogleIcon />
            <span>Continue with Google</span>
          </button>

          <button
            type="button"
            className="inpt-focusable"
            disabled={isDisabled}
            onClick={() => handleOAuthSignIn('github', 'GitHub')}
            onMouseEnter={() => setHoveredProvider('github')}
            onMouseLeave={() => setHoveredProvider('')}
            style={{
              ...styles.providerBtn,
              ...(isDisabled ? styles.providerBtnDisabled : {}),
              ...(!isDisabled && hoveredProvider === 'github' ? styles.providerBtnHover : {}),
            }}
          >
            <GitHubIcon />
            <span>Continue with GitHub</span>
          </button>
        </div>
      </div>

      <p style={styles.footer}>
        © {new Date().getFullYear()} INPT — Cloud Infrastructure Platform
      </p>
    </div>
  );
}

import { FormEvent, useEffect, useRef, useState } from 'react';
import { api, getToken, getUser, GoogleAuthResult, setSession } from '../api';
import Logo from '../Logo';

interface Props {
  failed: boolean;
  onDone: (linked: boolean) => void;
}

export default function GoogleCompletePage({ failed, onDone }: Props) {
  const started = useRef(false);
  const [result, setResult] = useState<GoogleAuthResult | null>(null);
  const [name, setName] = useState('');
  const [agreed, setAgreed] = useState(false);
  const [loading, setLoading] = useState(!failed);
  const [error, setError] = useState(failed ? 'Google 인증을 완료하지 못했습니다. 다시 시작해주세요.' : '');

  useEffect(() => {
    if (failed || started.current) return;
    started.current = true;
    // Guard the consuming login POST against StrictMode's repeated effect setup.
    void (async () => {
      try {
        const pending = await api.googleResult();
        if (pending.status === 'LOGIN_READY') {
          const login = await api.googleLogin();
          setSession(login.accessToken, login.user);
          onDone(false);
          return;
        }
        setResult(pending);
        setName(pending.name && Array.from(pending.name).length <= 30 ? pending.name : '');
      } catch (e) {
        setError(e instanceof Error ? e.message : 'Google 인증 결과를 확인하지 못했습니다.');
      } finally {
        setLoading(false);
      }
    })();
  }, [failed, onDone]);

  const submit = async (event: FormEvent) => {
    event.preventDefault();
    if (!result || !agreed) return;
    setLoading(true);
    setError('');
    try {
      if (result.status === 'SIGNUP_REQUIRED') {
        const login = await api.googleSignup(name, agreed);
        setSession(login.accessToken, login.user);
        onDone(false);
      } else if (result.status === 'LINK_CONFIRMATION_REQUIRED') {
        await api.googleLink(agreed);
        onDone(true);
      }
    } catch (e) {
      setError(e instanceof Error ? e.message : '처리하지 못했습니다.');
    } finally {
      setLoading(false);
    }
  };

  const cancel = async () => {
    setLoading(true);
    try {
      await api.googleCancel();
      onDone(false);
    } catch (e) {
      setError(e instanceof Error ? e.message : '인증 절차를 종료하지 못했습니다.');
      setLoading(false);
    }
  };

  return (
    <div className="login-wrap">
      <form className="login-card" onSubmit={submit}>
        <div className="login-logo"><Logo /></div>
        <h2>{result?.status === 'SIGNUP_REQUIRED' ? 'Google로 가입하기' :
          result?.status === 'LINK_CONFIRMATION_REQUIRED' ? 'Google 계정 연결' : 'Google 로그인'}</h2>
        {loading && <p role="status">처리 중…</p>}
        {result && <p>{result.email}</p>}
        {result?.status === 'LINK_CONFIRMATION_REQUIRED' && getUser() && <p>연결할 스케줄러 계정: {getUser()?.email}</p>}
        {result?.status === 'LINK_REQUIRED' && (
          <p>같은 이메일로 가입된 계정이 있습니다. 기존 계정으로 로그인한 뒤 마이페이지에서 Google 연결을 진행해주세요.</p>
        )}
        {result?.status === 'SIGNUP_REQUIRED' && (
          <label>이름<input value={name} onChange={(e) => setName(e.target.value)} required maxLength={30} /></label>
        )}
        {result?.status === 'LINK_CONFIRMATION_REQUIRED' && !getToken() && (
          <p className="error">기존 계정으로 다시 로그인한 뒤 연결을 시작해주세요.</p>
        )}
        {(result?.status === 'SIGNUP_REQUIRED' || result?.status === 'LINK_CONFIRMATION_REQUIRED') && (
          <>
            <label className="google-consent">
              <input type="checkbox" checked={agreed} onChange={(e) => setAgreed(e.target.checked)} required />
              이 Google 계정을 스케줄러 계정에 연결하고 로그인 수단으로 사용하는 데 동의합니다.
            </label>
            <button className="submit" type="submit" disabled={loading || !agreed}>
              {result.status === 'SIGNUP_REQUIRED' ? '동의하고 가입하기' : '동의하고 연결하기'}
            </button>
          </>
        )}
        {error && <p className="error" role="alert">{error}</p>}
        <button className="ghost" type="button" onClick={cancel} disabled={loading}>돌아가기</button>
      </form>
    </div>
  );
}

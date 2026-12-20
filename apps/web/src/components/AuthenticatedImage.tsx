import { useEffect, useState, type ReactElement } from 'react';
import {
  normalizeBaseUrl,
  useAuthStore,
  useConnectionStore,
} from '@locaflix/core-sdk';

export interface AuthenticatedImageProps {
  src: string | null | undefined;
  alt: string;
  className?: string;
}

export function AuthenticatedImage({
  src,
  alt,
  className,
}: AuthenticatedImageProps): ReactElement | null {
  const activeBaseUrl = useConnectionStore((s) => s.activeBaseUrl);
  const accessToken = useAuthStore((s) => s.accessToken);
  const [resolvedSrc, setResolvedSrc] = useState<string | null>(() => {
    if (!src) {
      return null;
    }
    return src.startsWith('http://') || src.startsWith('https://') ? src : null;
  });

  useEffect(() => {
    if (!src) {
      setResolvedSrc(null);
      return;
    }
    if (src.startsWith('http://') || src.startsWith('https://') || src.startsWith('data:')) {
      setResolvedSrc(src);
      return;
    }
    if (!accessToken || typeof URL.createObjectURL !== 'function') {
      setResolvedSrc(null);
      return;
    }

    const controller = new AbortController();
    let objectUrl: string | null = null;
    const fullUrl = `${normalizeBaseUrl(activeBaseUrl)}${src.startsWith('/') ? src : `/${src}`}`;

    async function loadBlob(): Promise<void> {
      try {
        const res = await fetch(fullUrl, {
          headers: { Authorization: `Bearer ${accessToken}` },
          cache: 'no-cache',
          signal: controller.signal,
        });
        if (!res.ok) {
          return;
        }
        const blob = await res.blob();
        if (controller.signal.aborted) {
          return;
        }
        objectUrl = URL.createObjectURL(blob);
        setResolvedSrc(objectUrl);
      } catch {
        // Fallback gradient surface renders cleanly
      }
    }

    void loadBlob();

    return () => {
      controller.abort();
      if (objectUrl !== null) {
        URL.revokeObjectURL(objectUrl);
      }
    };
  }, [src, activeBaseUrl, accessToken]);

  if (!resolvedSrc) {
    return null;
  }

  return <img src={resolvedSrc} alt={alt} className={className} loading="lazy" />;
}

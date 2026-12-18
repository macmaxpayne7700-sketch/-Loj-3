/**
 * Bounds concurrent HTTP request bodies before JSON parsing.
 * This is a per-process memory guard, not an authentication or billing limit.
 */
export function createRequestAdmissionMiddleware(gate, {
  status = 503,
  code = 'API_BUSY',
  message = 'Le serveur est momentanément occupé. Réessaie dans quelques secondes.',
} = {}) {
  if (!gate || typeof gate.tryAcquire !== 'function') {
    throw new TypeError('A request gate is required');
  }

  return (_req, res, next) => {
    const release = gate.tryAcquire();
    if (!release) {
      res.setHeader('Retry-After', '5');
      res.status(status).json({ code, error: message });
      return;
    }

    let released = false;
    const releaseOnce = () => {
      if (released) return;
      released = true;
      release();
    };

    res.once('finish', releaseOnce);
    res.once('close', releaseOnce);
    try {
      next();
    } catch (error) {
      releaseOnce();
      throw error;
    }
  };
}

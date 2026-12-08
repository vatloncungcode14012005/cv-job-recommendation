"""Sinh vector văn bản cho hồ sơ ứng viên (M44).

Dùng `paraphrase-multilingual-MiniLM-L12-v2` (384 chiều) — cùng model với pgvector
`embedding.vector(384)`. Model được nạp lười ở lần gọi đầu tiên để test và các endpoint
khác (health, trích xuất CV) không phải chờ tải model.
"""

import threading

MODEL_NAME = "paraphrase-multilingual-MiniLM-L12-v2"
DIMENSION = 384

_encoder = None
_lock = threading.Lock()


class ModelUnavailableError(Exception):
    """Không nạp được model (thiếu gói sentence-transformers hoặc lỗi tải model)."""


class Embedder:
    """Bọc SentenceTransformer; lần gọi đầu sẽ nạp model (tải từ HuggingFace nếu chưa cache)."""

    def __init__(self, model_name: str = MODEL_NAME) -> None:
        self.model_name = model_name

    def encode(self, text: str) -> list[float]:
        global _encoder
        if _encoder is None:
            with _lock:
                if _encoder is None:
                    try:
                        from sentence_transformers import SentenceTransformer
                    except ImportError as exception:
                        raise ModelUnavailableError(
                            "Chưa cài sentence-transformers. Chạy pip install -r requirements.txt."
                        ) from exception
                    try:
                        _encoder = SentenceTransformer(self.model_name)
                    except Exception as exception:
                        raise ModelUnavailableError(f"Không nạp được model {self.model_name}.") from exception

        vector = _encoder.encode(text, normalize_embeddings=True)
        values = [float(value) for value in vector]
        if len(values) != DIMENSION:
            raise ModelUnavailableError(
                f"Model trả vector {len(values)} chiều, cần đúng {DIMENSION} chiều."
            )
        return values


def get_embedder() -> Embedder:
    """FastAPI dependency để test có thể thay bằng embedder giả."""
    return Embedder()

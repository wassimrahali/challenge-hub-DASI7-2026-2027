from datetime import datetime
from uuid import uuid4

from sqlalchemy import JSON, Boolean, DateTime, Index, Integer, String
from sqlalchemy.orm import Mapped, mapped_column

from app.db.base import Base, utcnow


class Notification(Base):
    __tablename__ = "execution_notifications"
    __table_args__ = (Index("ix_execution_notifications_pending", "envoyee", "prochaine_tentative"),)

    id: Mapped[str] = mapped_column(String(36), primary_key=True, default=lambda: str(uuid4()))
    soumission_id: Mapped[str] = mapped_column(String(64), nullable=False, index=True)
    destination: Mapped[str] = mapped_column(String(16), nullable=False)
    payload: Mapped[dict] = mapped_column(JSON, nullable=False)
    envoyee: Mapped[bool] = mapped_column(Boolean, nullable=False, default=False)
    tentatives: Mapped[int] = mapped_column(Integer, nullable=False, default=0)
    cree_le: Mapped[datetime] = mapped_column(DateTime, nullable=False, default=utcnow)
    prochaine_tentative: Mapped[datetime] = mapped_column(DateTime, nullable=False, default=utcnow)

"""Outbox durable pour les statuts MS4 et les événements RabbitMQ."""
from alembic import op
import sqlalchemy as sa

revision = "0003"
down_revision = "0002"
branch_labels = None
depends_on = None


def upgrade():
    op.create_table("execution_notifications",
        sa.Column("id", sa.String(36), primary_key=True),
        sa.Column("soumission_id", sa.String(64), nullable=False),
        sa.Column("destination", sa.String(16), nullable=False),
        sa.Column("payload", sa.JSON(), nullable=False),
        sa.Column("envoyee", sa.Boolean(), nullable=False),
        sa.Column("tentatives", sa.Integer(), nullable=False),
        sa.Column("cree_le", sa.DateTime(), nullable=False),
        sa.Column("prochaine_tentative", sa.DateTime(), nullable=False))
    op.create_index("ix_execution_notifications_soumission_id", "execution_notifications", ["soumission_id"])
    op.create_index("ix_execution_notifications_pending", "execution_notifications", ["envoyee", "prochaine_tentative"])


def downgrade():
    op.drop_table("execution_notifications")

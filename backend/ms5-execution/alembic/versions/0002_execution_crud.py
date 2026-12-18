"""Ajouter la note et la date de suppression logique des exécutions."""
from alembic import op
import sqlalchemy as sa

revision = "0002"
down_revision = "0001"
branch_labels = None
depends_on = None


def upgrade() -> None:
    op.add_column("executions", sa.Column("note", sa.String(500), nullable=True))
    op.add_column("executions", sa.Column("supprimee_le", sa.DateTime(), nullable=True))


def downgrade() -> None:
    op.drop_column("executions", "supprimee_le")
    op.drop_column("executions", "note")

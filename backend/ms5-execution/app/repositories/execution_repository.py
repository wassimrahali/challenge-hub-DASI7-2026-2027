"""Accès aux données : seul endroit qui écrit du SQL / des requêtes ORM."""
from decimal import Decimal

from sqlalchemy import select
from sqlalchemy.orm import Session, selectinload

from app.db.base import utcnow
from app.models import Execution, ResultatTest, StatutExecution, Verdict


class ExecutionRepository:
    def __init__(self, session: Session) -> None:
        self.session = session

    # --- lecture -----------------------------------------------------------
    def get_by_soumission(
        self, soumission_id: str, *, include_deleted: bool = False, lock: bool = False
    ) -> Execution | None:
        stmt = (
            select(Execution)
            .where(Execution.soumission_id == soumission_id)
            .options(selectinload(Execution.resultats))
        )
        if not include_deleted:
            stmt = stmt.where(Execution.supprimee_le.is_(None))
        if lock:
            stmt = stmt.with_for_update()
        return self.session.execute(stmt).scalar_one_or_none()

    def lock_pending(self, soumission_id: str) -> Execution | None:
        stmt = (
            select(Execution)
            .where(
                Execution.soumission_id == soumission_id,
                Execution.supprimee_le.is_(None),
                Execution.statut == StatutExecution.EN_ATTENTE,
            )
            .with_for_update(skip_locked=True)
        )
        return self.session.execute(stmt).scalar_one_or_none()

    def list_executions(
        self,
        *,
        soumission_id: str | None = None,
        hackathon_id: str | None = None,
        probleme_id: str | None = None,
        equipe_id: str | None = None,
        statut: StatutExecution | None = None,
        limit: int = 50,
        offset: int = 0,
    ) -> list[Execution]:
        stmt = (
            select(Execution)
            .where(Execution.supprimee_le.is_(None))
            .options(selectinload(Execution.resultats))
        )
        if soumission_id is not None:
            stmt = stmt.where(Execution.soumission_id == soumission_id)
        if hackathon_id is not None:
            stmt = stmt.where(Execution.hackathon_id == hackathon_id)
        if probleme_id is not None:
            stmt = stmt.where(Execution.probleme_id == probleme_id)
        if equipe_id is not None:
            stmt = stmt.where(Execution.equipe_id == equipe_id)
        if statut is not None:
            stmt = stmt.where(Execution.statut == statut)
        stmt = (
            stmt.order_by(Execution.cree_le.desc(), Execution.id.desc())
            .limit(limit)
            .offset(offset)
        )
        return list(self.session.execute(stmt).scalars())

    def list_best_by_problem(self, probleme_id: str) -> list[Execution]:
        """Retourne la meilleure exécution terminée de chaque équipe pour un problème."""
        stmt = (
            select(Execution)
            .where(
                Execution.probleme_id == probleme_id,
                Execution.supprimee_le.is_(None),
                Execution.statut == StatutExecution.TERMINEE,
            )
            .options(selectinload(Execution.resultats))
            .order_by(
                Execution.equipe_id,
                Execution.pourcentage.desc(),
                Execution.executee_le.asc(),
                Execution.id.asc(),
            )
        )
        best_by_team: dict[str, Execution] = {}
        for execution in self.session.execute(stmt).scalars():
            best_by_team.setdefault(execution.equipe_id, execution)
        return sorted(
            best_by_team.values(),
            key=lambda execution: (-execution.pourcentage, execution.equipe_id),
        )

    def list_scores_a_envoyer(self, limit: int) -> list[Execution]:
        stmt = (
            select(Execution)
            .where(
                Execution.statut == StatutExecution.TERMINEE,
                Execution.score_transmis.is_(False),
                Execution.supprimee_le.is_(None),
            )
            .order_by(Execution.id)
            .limit(limit)
        )
        return list(self.session.execute(stmt).scalars())

    # --- écriture (flush uniquement ; le commit est fait par le service) ----
    def create(
        self, *, soumission_id: str, probleme_id: str, equipe_id: str, hackathon_id: str
    ) -> Execution:
        execution = Execution(
            soumission_id=soumission_id,
            probleme_id=probleme_id,
            equipe_id=equipe_id,
            hackathon_id=hackathon_id,
            statut=StatutExecution.EN_ATTENTE,
        )
        self.session.add(execution)
        self.session.flush()
        return execution

    def reset(self, execution: Execution, *, probleme_id: str, equipe_id: str, hackathon_id: str) -> None:
        """Remet une exécution en ERREUR à l'état EN_ATTENTE (réutilise la même ligne)."""
        execution.resultats.clear()
        execution.probleme_id = probleme_id
        execution.equipe_id = equipe_id
        execution.hackathon_id = hackathon_id
        execution.statut = StatutExecution.EN_ATTENTE
        execution.verdict = None
        execution.pourcentage = Decimal("0")
        execution.duree_ms = None
        execution.message_erreur = None
        execution.score_transmis = False
        execution.score_transmis_le = None
        execution.tentatives_score = 0
        execution.executee_le = None
        self.session.flush()

    def update_note(self, execution: Execution, note: str | None) -> None:
        execution.note = note

    def archive(self, execution: Execution) -> None:
        execution.supprimee_le = utcnow()

    def mark_running(self, execution: Execution) -> None:
        execution.statut = StatutExecution.EN_COURS
        self.session.flush()

    def save_results(
        self,
        execution: Execution,
        *,
        resultats: list[ResultatTest],
        verdict: Verdict,
        pourcentage: Decimal,
        duree_ms: int,
    ) -> None:
        execution.resultats.clear()
        execution.resultats.extend(resultats)
        execution.verdict = verdict
        execution.pourcentage = pourcentage
        execution.duree_ms = duree_ms
        execution.statut = StatutExecution.TERMINEE
        execution.executee_le = utcnow()
        self.session.flush()

    def mark_error(self, execution: Execution, message: str) -> None:
        execution.statut = StatutExecution.ERREUR
        execution.message_erreur = message
        execution.executee_le = utcnow()
        self.session.flush()

    def record_score_attempt(self, execution: Execution, *, success: bool) -> None:
        execution.tentatives_score += 1
        if success:
            execution.score_transmis = True
            execution.score_transmis_le = utcnow()
        self.session.flush()

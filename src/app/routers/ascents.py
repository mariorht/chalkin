"""
Ascents router - CRUD for individual ascents.
"""
from fastapi import APIRouter, Depends, HTTPException, status
from sqlalchemy.orm import Session

from app.db.base import get_db
from app.core.deps import get_current_user
from app.models.user import User
from app.models.ascent import Ascent
from app.models.session import Session as ClimbingSession
from app.schemas.ascent import AscentResponse, AscentUpdate
from app.services.achievements import safe_sync_user_achievements
from app.services.ascent_scope import normalize_ascent_scope
from app.routers.sessions import _validate_competition_tag

router = APIRouter(prefix="/ascents", tags=["Ascents"])


@router.get("/{ascent_id}", response_model=AscentResponse)
def get_ascent(
    ascent_id: int,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user)
):
    """
    Get a specific ascent.
    """
    ascent = db.query(Ascent).join(ClimbingSession).filter(
        Ascent.id == ascent_id,
        ClimbingSession.user_id == current_user.id
    ).first()
    
    if not ascent:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Ascent not found"
        )
    
    return ascent


@router.patch("/{ascent_id}", response_model=AscentResponse)
def update_ascent(
    ascent_id: int,
    ascent_data: AscentUpdate,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user)
):
    """
    Update an ascent.
    """
    ascent = db.query(Ascent).join(ClimbingSession).filter(
        Ascent.id == ascent_id,
        ClimbingSession.user_id == current_user.id
    ).first()
    
    if not ascent:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Ascent not found"
        )
    
    # If updating grade_id, verify it belongs to the session's gym
    target_grade = ascent.grade
    if ascent_data.grade_id:
        from app.models.grade import Grade
        grade = db.query(Grade).filter(Grade.id == ascent_data.grade_id).first()
        
        if not grade:
            raise HTTPException(
                status_code=status.HTTP_404_NOT_FOUND,
                detail="Grade not found"
            )
        
        if grade.gym_id != ascent.session.gym_id:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail="Grade does not belong to the session's gym"
            )

        if not grade.is_active:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail="Este grado está archivado y no admite bloques nuevos"
            )
        target_grade = grade

    update_data = ascent_data.model_dump(exclude_unset=True)

    # Validate league tagging whenever competition fields are modified
    if "competition_id" in update_data or "competition_block" in update_data:
        effective_comp_id = update_data.get("competition_id", ascent.competition_id)
        effective_block = update_data.get("competition_block", ascent.competition_block)
        if effective_comp_id is None:
            update_data["competition_block"] = None
        else:
            if effective_block is None:
                raise HTTPException(
                    status_code=status.HTTP_400_BAD_REQUEST,
                    detail="competition_block is required for league ascents",
                )
            _validate_competition_tag(
                db, effective_comp_id, ascent.session.gym_id, ascent.session.date
            )

    scope = normalize_ascent_scope(
        target_grade,
        board_type=update_data.get("board_type", ascent.board_type),
        climb_name=update_data.get("climb_name", ascent.climb_name),
        angle=update_data.get("angle", ascent.angle),
        competition_id=update_data.get("competition_id", ascent.competition_id),
    )
    update_data.update(scope)
    if update_data.get("competition_id") is None:
        update_data["competition_block"] = None

    for field, value in update_data.items():
        setattr(ascent, field, value)
    
    db.commit()
    db.refresh(ascent)
    safe_sync_user_achievements(db, current_user.id, scope="ascent")
    
    return ascent


@router.delete("/{ascent_id}", status_code=status.HTTP_204_NO_CONTENT)
def delete_ascent(
    ascent_id: int,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user)
):
    """
    Delete an ascent.
    """
    ascent = db.query(Ascent).join(ClimbingSession).filter(
        Ascent.id == ascent_id,
        ClimbingSession.user_id == current_user.id
    ).first()
    
    if not ascent:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Ascent not found"
        )
    
    db.delete(ascent)
    db.commit()
    safe_sync_user_achievements(db, current_user.id, scope="ascent")

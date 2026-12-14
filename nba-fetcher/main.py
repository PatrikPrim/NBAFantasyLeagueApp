from fastapi import FastAPI
from pydantic import BaseModel
from nba_api.stats.static import players
from nba_api.stats.endpoints import playergamelog
from nba_api.stats.endpoints import leaguegamelog
from nba_api.stats.endpoints import commonallplayers
from nba_api.stats.endpoints import playerindex

app = FastAPI()

#Data Model
class PlayerDTO(BaseModel):
    id: int
    full_name: str
    is_active: bool

class GameStatDTO(BaseModel):
    player_id: int
    game_date: str      # Format: "2025-12-11"
    points: int
    rebounds: int
    assists: int
    steals: int
    blocks: int
    turnovers: int

@app.get("/players", response_model=list[PlayerDTO])
def get_players_robust():
    try:
        # Fetch data for all players across teams (use default parameters for simplicity)
        player_index = playerindex.PlayerIndex()
        
        # This dataset usually returns the list of players
        raw_data = player_index.get_normalized_dict()['PlayerIndex']
        
        clean_list = []
        for p in raw_data:
            # We are using the column names provided by the PlayerIndex endpoint
            # We must handle the potential for nulls or missing data gracefully
            
            # TEAM_ID is the best proxy for "active"
            is_active_check = p.get('TEAM_ID', 0) != 0

            clean_list.append(PlayerDTO(
                id=p['PERSON_ID'], # This is the player's unique ID
                # "LeBron James"; skips empty parts for single-name players
                full_name=' '.join(part for part in (p.get('PLAYER_FIRST_NAME'), p.get('PLAYER_LAST_NAME')) if part),
                is_active=is_active_check
            ))
        return clean_list
        
    except Exception as e:
        # If the API fails, log it, and return an empty list gracefully
        print(f"ERROR: NBA API failed to fetch players using PlayerIndex: {e}")
        # Re-raise the exception to inform the Spring Boot service that the data is unavailable
        raise Exception("Failed to retrieve player list from NBA API. Check Python console for details.")

# Get All Stats for the 2026-27 Season
@app.get("/stats/season", response_model=list[GameStatDTO])
def get_season_stats():
    # 1. Fetch the data for the entire league (Player_Or_Team='P' means Players)
    # This might take 1-2 seconds to load because it's a lot of data.
    log = leaguegamelog.LeagueGameLog(season='2026-27', player_or_team_abbreviation='P')
    
    # 2. Get the data as a list of dictionaries
    # format: [{'PLAYER_ID': 2544, 'PTS': 30, ...}, {...}]
    raw_data = log.get_normalized_dict()['LeagueGameLog']
    
    clean_stats = []
    
    # 3. Map the messy NBA keys to our clean DTO
    for row in raw_data:
        clean_stats.append(GameStatDTO(
            player_id=row['PLAYER_ID'],
            game_date=row['GAME_DATE'],
            points=row['PTS'],
            rebounds=row['REB'],
            assists=row['AST'],
            steals=row['STL'],
            blocks=row['BLK'],
            turnovers=row['TOV']
        ))
        
    return clean_stats


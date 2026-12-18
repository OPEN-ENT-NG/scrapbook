# À propos de l'application scrapbook
    
* Licence : AGPL v3 - Copyright Edifice
* Financeur(s) : Edifice
* Développeur(s) : Edifice
* Description : cahier multimédia permettant de réaliser toute sorte de production numérique.

# Notes d'utilisation

## Pré-requis

```bash
node = 16.x (engines de package.json)
yarn = 1.22.19
```

## Installation

```bash
./build.sh init clean install
```

`install` construit le front (gulp) puis le backend Maven. Pour l'un ou l'autre seul :

### Frontend

```bash
./build.sh buildNode
```

### Backend

```bash
./build.sh buildGradle
```

`buildGradle` lance en réalité le build Maven (nom conservé pour compatibilité).

## No docker

Il est possible de lancer les commandes du `build.sh` sans Docker (lenteurs avec MacOS, ...)

```bash
./build.sh --no-docker clean install
```

## Watch

Pour développer et envoyer toute modification frontend sur son springboard / ode-dev-server

```bash
// avec docker
build.sh watch

// sans docker
build.sh --no-docker watch
```

## Déployer dans ent-core

## Configuration

Dans le fichier `deployment/scrapbook/conf.json.template` :

```json
    {
      "name": "fr.wseduc~scrap-book~${scrapbookVersion}",
      "config": {
        "main" : "fr.wseduc.scrapbook.ScrapBook",
        "port" : 8220,
        "app-name" : "Cahier Multimédia",
        "app-address" : "/scrapbook",
        "app-icon" : "scrap-book-large",
        "app-type" : "END_USER",
        "app-displayName": "scrapbook",
        "host": "${host}",
        "ssl" : $ssl,
        "integration-mode" : "HTTP",
        "app-registry.port" : 8012,
        "auto-redeploy": false,
        "mode" : "${mode}",
        "use-explorer-folder-api": true,
        "use-explorer-ui": true,
        "entcore.port" : 8009
      }
    }
```

Il n'y a plus de route à déclarer : dans le springboard, Traefik envoie `/scrapbook` au module, que vertx-service-launcher enregistre automatiquement (préfixe tiré de `path-prefix`, ou à défaut du nom de la classe `main` en minuscules).


Ce dépôt est un miroir officiel du dépôt Edifice : https://github.com/edificeio/scrapbook

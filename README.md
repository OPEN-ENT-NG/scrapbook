# À propos de l'application scrapbook
    
* Licence : Copyright Edifice
* Financeur(s) : Edifice
* Développeur(s) : Edifice
* Description : cahier multimédia permettant de réaliser toute sorte de production numérique.

# Notes d'utilisation

## Pré-requis

```bash
node = >=16.17.1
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

## Déploier dans ent-core

## Configuration

Dans le fichier `/infra/src/main/resources/mod.json` :

Déclarer l'application dans `"one-modules"`:

```bash
{
	"name": "fr.wseduc~scrapbook~0.1-SNAPSHOT"
}
```

Associer une route d'entée à la configuration du module proxy intégré (`"name": "com.wse~http-proxy~1.0.0"`) :

```bash
{
	"location": "/scrapbook",
	"proxy_pass": "http://localhost:8020"
}
```

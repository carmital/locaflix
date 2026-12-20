import { AppRegistry } from 'react-native';
import { App } from './src/App.js';
import appConfig from './app.json';

AppRegistry.registerComponent(appConfig.name, () => App);

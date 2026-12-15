/**
 * Apollo Client Configuration
 * Sets up GraphQL client with authentication and error handling
 */

import { storageService } from '@/src/services/storage.service';
import {
  ApolloClient,
  ApolloLink,
  from,
  HttpLink,
  InMemoryCache,
  Observable,
} from '@apollo/client';
import { onError } from '@apollo/client/link/error';

// Cache configuration
const cache = new InMemoryCache({
  typePolicies: {
    Query: {
      fields: {
        // Configure caching strategies for specific fields if needed
        dockerContainers: {
          merge(existing = [], incoming) {
            return incoming;
          },
        },
      },
    },
  },
});

/**
 * Accepts what people actually type for a server address (issue #14):
 * "192.168.1.20" -> "http://192.168.1.20/graphql", "tower.myunraid.net" -> "https://tower.myunraid.net/graphql".
 * Full URLs with a scheme and a path are left alone.
 */
export const normalizeServerUrl = (raw: string): string => {
  let text = raw.trim();
  if (!text) return text;
  if (!/^[a-z][a-z0-9+.-]*:\/\//i.test(text)) {
    const host = text.split('/')[0].toLowerCase();
    text = (host.endsWith('unraid.net') ? 'https://' : 'http://') + text;
  }
  const match = text.match(/^([a-z][a-z0-9+.-]*:\/\/[^/?#]+)(\/[^?#]*)?(.*)$/i);
  if (!match) return text;
  const [, origin, path = '', rest] = match;
  return `${origin}${path === '' || path === '/' ? '/graphql' : path}${rest}`;
};

// Create HTTP link with dynamic URI
const createHttpLink = (serverIP: string) => {
  const uri = normalizeServerUrl(serverIP);

  return new HttpLink({
    uri,

  });
};

// Authentication middleware
const authLink = new ApolloLink((operation, forward) => {
  return new Observable((observer) => {
    storageService
      .getApiKey()
      .then((apiKey) => {
        if (apiKey) {
          operation.setContext(({ headers = {} }) => ({
            headers: {
              ...headers,
              'x-api-key': apiKey,
            },
          }));
        }
        return forward(operation);
      })
      .then((observable) => {
        observable.subscribe({
          next: observer.next.bind(observer),
          error: observer.error.bind(observer),
          complete: observer.complete.bind(observer),
        });
      })
      .catch((error) => {
        observer.error(error);
      });
  });
});

// Error handling link
const errorLink = onError((error: any) => {
  if (error.graphQLErrors) {
    error.graphQLErrors.forEach((err: any) => {
      console.error(
        `[GraphQL error]: Message: ${err.message || 'Unknown'}, Location: ${err.locations}, Path: ${err.path}`
      );
    });
  }

  if (error.networkError) {
    console.error(`[Network error]: ${error.networkError}`);
  }
});

// Create Apollo Client instance with dynamic server IP
const createApolloClient = async () => {
  const serverIP = await storageService.getServerIP();

  if (!serverIP) {
    // Return a minimal client if no server is configured (before login)
    // This allows the app to render, but queries will fail gracefully
    // The client will be recreated after login with the user's server URL
    return new ApolloClient({
      link: from([
        errorLink,
        authLink,
        createHttpLink(''), // Empty URL - will fail gracefully if used before login
      ]),
      cache,
      defaultOptions: {
        watchQuery: {
          fetchPolicy: 'cache-and-network',
          errorPolicy: 'all',
        },
        query: {
          fetchPolicy: 'network-only',
          errorPolicy: 'all',
        },
        mutate: {
          errorPolicy: 'all',
        },
      },
    });
  }

  // Use the exact server URL the user provided
  return new ApolloClient({
    link: from([errorLink, authLink, createHttpLink(serverIP)]),
    cache,
    defaultOptions: {
      watchQuery: {
        fetchPolicy: 'cache-and-network',
        errorPolicy: 'all',
      },
      query: {
        fetchPolicy: 'network-only',
        errorPolicy: 'all',
      },
      mutate: {
        errorPolicy: 'all',
      },
    },
  });
};

// Export client creation function
export { createApolloClient };

// For testing purposes, allow direct client creation with server IP
export const createApolloClientWithServer = (serverIP: string) => {
  return new ApolloClient({
    link: from([errorLink, authLink, createHttpLink(serverIP)]),
    cache,
    defaultOptions: {
      watchQuery: {
        fetchPolicy: 'cache-and-network',
        errorPolicy: 'all',
      },
      query: {
        fetchPolicy: 'network-only',
        errorPolicy: 'all',
      },
      mutate: {
        errorPolicy: 'all',
      },
    },
  });
};

